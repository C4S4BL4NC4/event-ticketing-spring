package com.java.eventticketingspring.payment;

import com.java.eventticketingspring.common.ApiException;
import org.springframework.http.HttpStatus;

/** The payment provider refused the charge (HTTP 402). Rolls back the whole checkout transaction. */
public class PaymentDeclinedException extends ApiException {
    public PaymentDeclinedException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, "payment-declined", "Payment declined", message);
    }
}
