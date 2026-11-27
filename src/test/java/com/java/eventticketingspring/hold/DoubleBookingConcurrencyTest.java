package com.java.eventticketingspring.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.java.eventticketingspring.seat.SeatRepository;
import com.java.eventticketingspring.seat.SeatStatus;
import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.Race;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The headline guarantee: when many customers try to hold the same seat at the same instant,
 * exactly one wins. These tests go through the real HTTP stack and a real PostgreSQL.
 */
class DoubleBookingConcurrencyTest extends AbstractIntegrationTest {

    private static final int CONTENDERS = 20;

    @Autowired SeatRepository seats;
    @Autowired SeatHoldRepository holds;
    @Autowired JdbcTemplate jdbc;

    private int hold(String bearer, Created event) throws Exception {
        return mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(event.firstSeatId())))
                .andReturn().getResponse().getStatus();
    }

    /** Repeated so a flaky race (passing "by luck") would show up. */
    @RepeatedTest(5)
    void whenManyCustomersGrabTheLastSeatExactlyOneWins() throws Exception {
        Created event = TestEvents.eventWithSeats(mvc, TestUsers.bearer(mvc, "ORGANIZER"), 1);

        // Each contender is a distinct customer, all released at the same instant.
        List<Callable<Integer>> attempts = TestUsers.customers(mvc, CONTENDERS).stream()
                .<Callable<Integer>>map(customer -> () -> hold(customer, event))
                .toList();
        List<Integer> statuses = Race.run(attempts);

        assertThat(statuses).as("exactly one winner, everyone else conflicts")
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201).hasSize(1);
        assertThat(holds.countBySeatIdAndStatus(event.firstSeatId(), HoldStatus.ACTIVE)).as("active holds in DB").isEqualTo(1);
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.HELD);
    }

    /** Even if application logic were bypassed entirely, the database refuses a second active hold. */
    @Test
    void databaseItselfRejectsTwoActiveHoldsOnOneSeat() throws Exception {
        Created event = TestEvents.eventWithSeats(mvc, TestUsers.bearer(mvc, "ORGANIZER"), 1);
        assertThat(hold(TestUsers.bearer(mvc, "CUSTOMER"), event)).isEqualTo(201);

        Long userId = jdbc.queryForObject("select user_id from seat_holds where seat_id = ?", Long.class, event.firstSeatId());

        assertThatThrownBy(() -> jdbc.update(
                "insert into seat_holds (seat_id, user_id, expires_at, status) values (?, ?, now() + interval '10 minutes', 'ACTIVE')",
                event.firstSeatId(), userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
