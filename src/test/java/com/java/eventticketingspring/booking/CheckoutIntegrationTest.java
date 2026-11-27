package com.java.eventticketingspring.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.hold.HoldStatus;
import com.java.eventticketingspring.hold.SeatHoldRepository;
import com.java.eventticketingspring.payment.PaymentGateway;
import com.java.eventticketingspring.payment.PaymentRepository;
import com.java.eventticketingspring.seat.SeatRepository;
import com.java.eventticketingspring.seat.SeatStatus;
import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.Json;
import com.java.eventticketingspring.support.MutableClock;
import com.java.eventticketingspring.support.MutableClockConfig;
import com.java.eventticketingspring.support.Race;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;

@Import(MutableClockConfig.class)
class CheckoutIntegrationTest extends AbstractIntegrationTest {

    @Autowired MutableClock clock;
    @Autowired SeatRepository seats;
    @Autowired SeatHoldRepository holds;
    @Autowired BookingRepository bookings;
    @Autowired PaymentRepository payments;
    @MockitoSpyBean PaymentGateway gateway;

    String organizer;
    String alice;
    String bob;
    Created event;
    long aliceId;
    long holdId;

    @BeforeEach
    void setUp() throws Exception {
        clock.reset();
        organizer = TestUsers.bearer(mvc, "ORGANIZER");
        alice = TestUsers.bearer(mvc, "CUSTOMER");
        bob = TestUsers.bearer(mvc, "CUSTOMER");
        event = TestEvents.eventWithSeats(mvc, organizer, 2);
        aliceId = Json.longAt(mvc.perform(get("/api/v1/users/me").header("Authorization", alice))
                .andReturn().getResponse().getContentAsString(), "$.id");
        holdId = holdSeat(alice, event.firstSeatId());
    }

    private long holdSeat(String bearer, long seatId) throws Exception {
        return Json.longAt(mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(seatId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions pay(String bearer, long hold, String key, String token) throws Exception {
        var request = post("/api/v1/holds/{id}/pay", hold).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"paymentToken\":\"%s\"}".formatted(token));
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mvc.perform(request);
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    // ---- happy path -------------------------------------------------------------------------

    @Test
    void successfulPaymentConfirmsBookingAndBooksSeat() throws Exception {
        pay(alice, holdId, newKey(), "tok_visa")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.total").value(10.00))
                .andExpect(jsonPath("$.seatIds[0]").value(event.firstSeatId()));

        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.BOOKED);
        assertThat(holds.findById(holdId).orElseThrow().getStatus()).isEqualTo(HoldStatus.CONVERTED);

        mvc.perform(get("/api/v1/bookings/me").header("Authorization", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("CONFIRMED"));
    }

    // ---- idempotency ------------------------------------------------------------------------

    @Test
    void doubleClickWithSameKeyChargesOnlyOnce() throws Exception {
        String key = newKey();
        String first = pay(alice, holdId, key, "tok_visa").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var second = pay(alice, holdId, key, "tok_visa").andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse();

        assertThat(second.getContentAsString()).as("replay returns the original response").isEqualTo(first);
        verify(gateway, times(1)).charge(anyString(), any(), anyString());
        assertThat(payments.countByHoldId(holdId)).isEqualTo(1);
        assertThat(bookings.countByUserId(aliceId)).isEqualTo(1);
    }

    @Test
    void sameKeyForADifferentHoldIsRejected() throws Exception {
        String key = newKey();
        pay(alice, holdId, key, "tok_visa").andExpect(status().isCreated());
        long otherHold = holdSeat(alice, event.firstSeatId() + 1);

        pay(alice, otherHold, key, "tok_visa").andExpect(status().isConflict());
        verify(gateway, times(1)).charge(anyString(), any(), anyString());
    }

    @Test
    void payingAnAlreadyPaidHoldWithANewKeyIsRejectedAndNotChargedAgain() throws Exception {
        pay(alice, holdId, newKey(), "tok_visa").andExpect(status().isCreated());
        pay(alice, holdId, newKey(), "tok_visa").andExpect(status().isConflict());

        verify(gateway, times(1)).charge(anyString(), any(), anyString());
        assertThat(bookings.countByUserId(aliceId)).isEqualTo(1);
    }

    @Test
    void concurrentDuplicateRequestsWithSameKeyProduceOneBookingAndOneCharge() throws Exception {
        String key = newKey();
        List<MockHttpServletResponse> responses =
                Race.run(8, () -> pay(alice, holdId, key, "tok_visa").andReturn().getResponse());

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(responses).extracting(r -> Json.longAt(r.getContentAsString(), "$.id"))
                .as("every duplicate got the same booking").hasSize(8).containsOnly(Json.longAt(responses.get(0).getContentAsString(), "$.id"));
        verify(gateway, times(1)).charge(anyString(), any(), anyString());
        assertThat(payments.countByHoldId(holdId)).isEqualTo(1);
        assertThat(bookings.countByUserId(aliceId)).isEqualTo(1);
    }

    @Test
    void concurrentPaymentsWithDifferentKeysForOneHoldYieldExactlyOneBooking() throws Exception {
        // Each attempt uses its own key, so only the hold itself can stop the duplicates.
        List<Callable<Integer>> attempts = IntStream.range(0, 8)
                .<Callable<Integer>>mapToObj(i -> () -> pay(alice, holdId, newKey(), "tok_visa").andReturn().getResponse().getStatus())
                .toList();
        List<Integer> statuses = Race.run(attempts);

        assertThat(statuses).containsOnly(201, 409).filteredOn(s -> s == 201).hasSize(1);
        assertThat(bookings.countByUserId(aliceId)).isEqualTo(1);
        verify(gateway, times(1)).charge(anyString(), any(), anyString());
    }

    // ---- transactional rollback -------------------------------------------------------------

    @Test
    void declinedPaymentRollsEverythingBack() throws Exception {
        String key = newKey();
        pay(alice, holdId, key, "tok_decline")
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.title").value("Payment declined"));

        // The charge runs AFTER the booking and seat update, yet none of it may survive.
        assertThat(bookings.countByUserId(aliceId)).as("no booking").isZero();
        assertThat(payments.countByHoldId(holdId)).as("no payment row").isZero();
        assertThat(holds.findById(holdId).orElseThrow().getStatus()).as("hold untouched").isEqualTo(HoldStatus.ACTIVE);
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).as("seat still held").isEqualTo(SeatStatus.HELD);

        // The customer can try again with a working card, reusing the same key.
        pay(alice, holdId, key, "tok_visa").andExpect(status().isCreated());
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void expiredHoldCannotBePaidFor() throws Exception {
        clock.advance(Duration.ofMinutes(11));

        pay(alice, holdId, newKey(), "tok_visa").andExpect(status().isConflict());

        assertThat(bookings.countByUserId(aliceId)).isZero();
        assertThat(seats.findById(event.firstSeatId()).orElseThrow().getStatus()).isNotEqualTo(SeatStatus.BOOKED);
    }

    // ---- authorization & validation ---------------------------------------------------------

    @Test
    void cannotPayForSomeoneElsesHold() throws Exception {
        pay(bob, holdId, newKey(), "tok_visa").andExpect(status().isForbidden());
        assertThat(bookings.countByUserId(aliceId)).isZero();
    }

    @Test
    void organizerCannotPay() throws Exception {
        pay(organizer, holdId, newKey(), "tok_visa").andExpect(status().isForbidden());
    }

    @Test
    void missingIdempotencyKeyIs400() throws Exception {
        pay(alice, holdId, null, "tok_visa").andExpect(status().isBadRequest());
    }

    @Test
    void unknownHoldIs404() throws Exception {
        pay(alice, 99999999L, newKey(), "tok_visa").andExpect(status().isNotFound());
    }
}
