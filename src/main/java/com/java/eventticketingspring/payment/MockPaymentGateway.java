package com.java.eventticketingspring.payment;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/** Fake provider: approves everything except the token {@code tok_decline}. */
@Component
public class MockPaymentGateway implements PaymentGateway {

    public static final String DECLINE_TOKEN = "tok_decline";

    @Override
    public void charge(String paymentToken, BigDecimal amount, String idempotencyKey) {
        if (DECLINE_TOKEN.equals(paymentToken)) {
            throw new PaymentDeclinedException("The card was declined.");
        }
    }
}
