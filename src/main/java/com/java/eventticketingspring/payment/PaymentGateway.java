package com.java.eventticketingspring.payment;

import java.math.BigDecimal;

/** Boundary to an external payment provider. Swap the implementation to integrate a real one. */
public interface PaymentGateway {

    /**
     * @param idempotencyKey forwarded so a real provider can also de-duplicate the charge
     * @throws PaymentDeclinedException if the provider refuses the charge
     */
    void charge(String paymentToken, BigDecimal amount, String idempotencyKey);
}
