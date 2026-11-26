package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Idempotent "Pay" entry point. Deliberately NOT @Transactional: it must observe the outcome of the
 * inner transaction (including a unique-constraint failure from a concurrent duplicate) and react.
 */
@Service
public class CheckoutService {

    public record Result(BookingResponse booking, boolean replayed) {}

    private final CheckoutTransaction tx;

    CheckoutService(CheckoutTransaction tx) {
        this.tx = tx;
    }

    public Result pay(Long userId, Long holdId, String idempotencyKey, String paymentToken) {
        // Fast path: this exact request already completed -> return the original result, charge nothing.
        Optional<BookingResponse> previous = tx.replay(userId, holdId, idempotencyKey);
        if (previous.isPresent()) {
            return new Result(previous.get(), true);
        }
        try {
            return new Result(tx.process(userId, holdId, idempotencyKey, paymentToken), false);
        } catch (DataIntegrityViolationException e) {
            // Lost a race with a duplicate request carrying the same key: its transaction has now
            // committed, so replay its result. If nothing matches, it was a different conflict.
            return tx.replay(userId, holdId, idempotencyKey)
                    .map(b -> new Result(b, true))
                    .orElseThrow(() -> e);
        }
    }
}
