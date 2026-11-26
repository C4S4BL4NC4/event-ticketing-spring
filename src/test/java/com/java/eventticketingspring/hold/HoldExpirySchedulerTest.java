package com.java.eventticketingspring.hold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.java.eventticketingspring.seat.SeatRepository;
import com.java.eventticketingspring.seat.SeatStatus;
import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.MutableClock;
import com.java.eventticketingspring.support.MutableClockConfig;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Proves the @Scheduled sweeper is actually wired up and frees seats on its own. */
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
@TestPropertySource(properties = {"app.holds.sweeper.enabled=true", "app.holds.sweep-interval-ms=100"})
// This context runs a live sweeper on a moved clock; discard it so it can't touch other tests' data.
@DirtiesContext
class HoldExpirySchedulerTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired MutableClock clock;
    @Autowired SeatRepository seats;

    @Test
    void schedulerReleasesExpiredHoldAutomatically() throws Exception {
        String organizer = TestUsers.bearer(mvc, "ORGANIZER");
        String alice = TestUsers.bearer(mvc, "CUSTOMER");
        Created event = TestEvents.eventWithSeats(mvc, organizer, 1);
        mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", alice)
                .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(event.firstSeatId())));
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.HELD);

        clock.advance(Duration.ofMinutes(11));

        Awaitility.await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.AVAILABLE));
    }
}
