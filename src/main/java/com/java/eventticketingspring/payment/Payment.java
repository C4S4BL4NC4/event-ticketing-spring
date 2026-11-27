package com.java.eventticketingspring.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "hold_id", nullable = false, updatable = false)
    private Long holdId;

    @Column(name = "booking_id")
    private Long bookingId;

    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    public Payment(Long userId, Long holdId, BigDecimal amount, String idempotencyKey) {
        this.userId = userId;
        this.holdId = holdId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
    }

    public void markSucceeded(Long bookingId) {
        this.bookingId = bookingId;
        this.status = PaymentStatus.SUCCEEDED;
    }
}
