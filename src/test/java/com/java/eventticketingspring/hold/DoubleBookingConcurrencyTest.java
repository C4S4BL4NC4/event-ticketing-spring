package com.java.eventticketingspring.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.java.eventticketingspring.seat.SeatRepository;
import com.java.eventticketingspring.seat.SeatStatus;
import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The headline guarantee: when many customers try to hold the same seat at the same instant,
 * exactly one wins. These tests go through the real HTTP stack and a real PostgreSQL.
 */
@AutoConfigureMockMvc
class DoubleBookingConcurrencyTest extends AbstractIntegrationTest {

    private static final int CONTENDERS = 20;

    @Autowired MockMvc mvc;
    @Autowired SeatRepository seats;
    @Autowired SeatHoldRepository holds;
    @Autowired JdbcTemplate jdbc;

    /** Repeated so a flaky race (passing "by luck") would show up. */
    @RepeatedTest(5)
    void whenManyCustomersGrabTheLastSeatExactlyOneWins() throws Exception {
        String organizer = TestUsers.bearer(mvc, "ORGANIZER");
        Created event = TestEvents.eventWithSeats(mvc, organizer, 1);
        long seatId = event.firstSeatId();

        // Each contender is a distinct customer.
        List<String> customers = new ArrayList<>();
        for (int i = 0; i < CONTENDERS; i++) {
            customers.add(TestUsers.bearer(mvc, "CUSTOMER"));
        }

        ExecutorService pool = Executors.newFixedThreadPool(CONTENDERS);
        CountDownLatch ready = new CountDownLatch(CONTENDERS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (String customer : customers) {
            Callable<Integer> attempt = () -> {
                ready.countDown();
                go.await();               // release everyone at the same moment
                return mvc.perform(post("/api/v1/events/{id}/holds", event.eventId())
                                .header("Authorization", customer)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"seatId\":%d}".formatted(seatId)))
                        .andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(attempt));
        }
        ready.await();
        go.countDown();

        int created = 0;
        int conflicts = 0;
        for (Future<Integer> f : results) {
            int status = f.get(30, TimeUnit.SECONDS);
            if (status == 201) created++;
            else if (status == 409) conflicts++;
            else throw new AssertionError("Unexpected HTTP status " + status);
        }
        pool.shutdown();

        assertThat(created).as("successful holds").isEqualTo(1);
        assertThat(conflicts).as("rejected holds").isEqualTo(CONTENDERS - 1);
        assertThat(holds.countBySeatIdAndStatus(seatId, HoldStatus.ACTIVE)).as("active holds in DB").isEqualTo(1);
        assertThat(seats.findById(seatId).orElseThrow().getStatus()).isEqualTo(SeatStatus.HELD);
    }

    /** Even if application logic were bypassed entirely, the database refuses a second active hold. */
    @Test
    void databaseItselfRejectsTwoActiveHoldsOnOneSeat() throws Exception {
        String organizer = TestUsers.bearer(mvc, "ORGANIZER");
        Created event = TestEvents.eventWithSeats(mvc, organizer, 1);
        String alice = TestUsers.bearer(mvc, "CUSTOMER");
        mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", alice)
                .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(event.firstSeatId())));

        Long userId = jdbc.queryForObject("select user_id from seat_holds where seat_id = ?", Long.class, event.firstSeatId());

        assertThatThrownBy(() -> jdbc.update(
                "insert into seat_holds (seat_id, user_id, expires_at, status) values (?, ?, now() + interval '10 minutes', 'ACTIVE')",
                event.firstSeatId(), userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
