package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import com.java.eventticketingspring.common.ConflictException;
import com.java.eventticketingspring.common.ForbiddenException;
import com.java.eventticketingspring.common.NotFoundException;
import com.java.eventticketingspring.hold.SeatHold;
import com.java.eventticketingspring.hold.SeatHoldRepository;
import com.java.eventticketingspring.payment.Payment;
import com.java.eventticketingspring.payment.PaymentGateway;
import com.java.eventticketingspring.payment.PaymentRepository;
import com.java.eventticketingspring.seat.Seat;
import com.java.eventticketingspring.seat.SeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The transactional core of checkout. Kept in its own bean so {@link CheckoutService} can call it
 * through the Spring proxy and still react to a rolled-back transaction.
 */
@Component
class CheckoutTransaction {

    private final SeatHoldRepository holds;
    private final SeatRepository seats;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final Clock clock;

    CheckoutTransaction(SeatHoldRepository holds, SeatRepository seats, BookingRepository bookings,
                        PaymentRepository payments, PaymentGateway gateway, Clock clock) {
        this.holds = holds;
        this.seats = seats;
        this.bookings = bookings;
        this.payments = payments;
        this.gateway = gateway;
        this.clock = clock;
    }

    /**
     * All-or-nothing: claim idempotency key -> convert hold -> book seat -> create booking -> charge.
     * Any exception (declined card, expired hold, constraint violation) rolls back every step.
     */
    @Transactional
    BookingResponse process(Long userId, Long holdId, String idempotencyKey, String paymentToken) {
        SeatHold hold = holds.findById(holdId)
                .orElseThrow(() -> new NotFoundException("Hold " + holdId + " not found."));
        if (!hold.getUserId().equals(userId)) {
            throw new ForbiddenException("You can only pay for your own holds.");
        }
        Seat seat = seats.findById(hold.getSeatId()).orElseThrow();
        BigDecimal amount = seat.getPrice();

        // 1. Claim the idempotency key FIRST. A concurrent request with the same key blocks on the
        //    unique index here until we commit, then fails and is turned into a replay.
        Payment payment = payments.saveAndFlush(new Payment(userId, holdId, amount, idempotencyKey));

        // 2. Hold must still be ACTIVE and unexpired (atomic; races with the sweeper are settled by the row lock).
        if (holds.convert(holdId, clock.instant()) == 0) {
            throw new ConflictException("Hold has expired or is no longer active.");
        }

        // 3. Seat HELD -> BOOKED.
        if (seats.book(seat.getId()) == 0) {
            throw new IllegalStateException("Seat " + seat.getId() + " was not HELD while its hold was ACTIVE");
        }

        // 4. Booking record.
        Booking booking = bookings.saveAndFlush(
                new Booking(userId, amount, Set.of(seat.getId()), clock.instant().truncatedTo(ChronoUnit.MICROS)));

        // 5. Charge. A decline throws and undoes steps 1-4.
        gateway.charge(paymentToken, amount, idempotencyKey);

        Payment saved = payments.findById(payment.getId()).orElseThrow();
        saved.markSucceeded(booking.getId());
        payments.saveAndFlush(saved);
        return BookingResponse.from(booking);
    }

    /** Returns the stored result if this (user, key) was already processed. */
    @Transactional(readOnly = true)
    Optional<BookingResponse> replay(Long userId, Long holdId, String idempotencyKey) {
        return payments.findByUserIdAndIdempotencyKey(userId, idempotencyKey).map(p -> {
            if (!p.getHoldId().equals(holdId)) {
                throw new ConflictException("This Idempotency-Key was already used for a different request.");
            }
            return bookings.findById(p.getBookingId()).map(BookingResponse::from).orElseThrow();
        });
    }
}
