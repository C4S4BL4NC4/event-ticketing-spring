package com.java.eventticketingspring.hold;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "seat_holds")
public class SeatHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "seat_id", nullable = false, updatable = false)
    private Long seatId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HoldStatus status;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected SeatHold() {}

    public SeatHold(Long seatId, Long userId, Instant expiresAt) {
        this.seatId = seatId;
        this.userId = userId;
        this.expiresAt = expiresAt;
        this.status = HoldStatus.ACTIVE;
    }

    public Long getId() { return id; }
    public Long getSeatId() { return seatId; }
    public Long getUserId() { return userId; }
    public Instant getExpiresAt() { return expiresAt; }
    public HoldStatus getStatus() { return status; }

    public void setStatus(HoldStatus status) { this.status = status; }
}
