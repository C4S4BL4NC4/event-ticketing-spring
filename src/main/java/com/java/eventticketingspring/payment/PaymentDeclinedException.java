package com.java.eventticketingspring.payment;

/** The payment provider refused the charge (HTTP 402). Rolls back the whole checkout transaction. */
public class PaymentDeclinedException extends RuntimeException {
    public PaymentDeclinedException(String message) {
        super(message);
    }
}
