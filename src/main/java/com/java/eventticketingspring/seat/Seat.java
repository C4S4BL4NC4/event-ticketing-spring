package com.java.eventticketingspring.seat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "seats")
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, updatable = false)
    private Long eventId;

    @Column(nullable = false, updatable = false)
    private String label;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SeatStatus status;

    /** Optimistic lock: a concurrent update to the same seat fails instead of silently overwriting. */
    @Version
    private long version;

    protected Seat() {}

    public Seat(Long eventId, String label, BigDecimal price) {
        this.eventId = eventId;
        this.label = label;
        this.price = price;
        this.status = SeatStatus.AVAILABLE;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getLabel() { return label; }
    public BigDecimal getPrice() { return price; }
    public SeatStatus getStatus() { return status; }
    public long getVersion() { return version; }
}
