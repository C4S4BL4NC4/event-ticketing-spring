package com.java.eventticketingspring.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.seat.SeatRepository;
import com.java.eventticketingspring.seat.SeatStatus;
import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.MutableClock;
import com.java.eventticketingspring.support.MutableClockConfig;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Hold expiry logic, driven by a controllable clock instead of real waiting. */
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class HoldExpiryTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired MutableClock clock;
    @Autowired HoldExpiryService expiry;
    @Autowired SeatRepository seats;
    @Autowired SeatHoldRepository holds;

    String alice;
    String bob;
    Created event;

    @BeforeEach
    void setUp() throws Exception {
        clock.reset();
        String organizer = TestUsers.bearer(mvc, "ORGANIZER");
        alice = TestUsers.bearer(mvc, "CUSTOMER");
        bob = TestUsers.bearer(mvc, "CUSTOMER");
        event = TestEvents.eventWithSeats(mvc, organizer, 1);
    }

    private ResultActions hold(String bearer) throws Exception {
        return mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(event.firstSeatId())));
    }

    private long holdIdOf(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void holdStillActiveBeforeTtlElapses() throws Exception {
        long holdId = holdIdOf(hold(alice).andExpect(status().isCreated()));

        clock.advance(Duration.ofMinutes(9));
        expiry.expireStaleHolds();

        assertThat(holds.findById(holdId).orElseThrow().getStatus()).isEqualTo(HoldStatus.ACTIVE);
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.HELD);
    }

    @Test
    void sweepReleasesSeatOnceTtlElapses() throws Exception {
        long holdId = holdIdOf(hold(alice).andExpect(status().isCreated()));

        clock.advance(Duration.ofMinutes(11));
        int released = expiry.expireStaleHolds();

        assertThat(released).isGreaterThanOrEqualTo(1);
        assertThat(holds.findById(holdId).orElseThrow().getStatus()).isEqualTo(HoldStatus.EXPIRED);
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void sweepIsIdempotent() throws Exception {
        hold(alice).andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(11));
        expiry.expireStaleHolds();

        // Second run has nothing of ours left to do and must not break anything.
        expiry.expireStaleHolds();
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void expiredSeatCanBeHeldByAnotherCustomerWithoutWaitingForSweeper() throws Exception {
        long aliceHold = holdIdOf(hold(alice).andExpect(status().isCreated()));
        hold(bob).andExpect(status().isConflict()); // still within TTL

        clock.advance(Duration.ofMinutes(11));
        hold(bob).andExpect(status().isCreated());  // lazy expiry frees it on demand

        assertThat(holds.findById(aliceHold).orElseThrow().getStatus()).isEqualTo(HoldStatus.EXPIRED);
        assertThat(holds.countBySeatIdAndStatus(event.firstSeatId(), HoldStatus.ACTIVE)).isEqualTo(1);
    }
}
