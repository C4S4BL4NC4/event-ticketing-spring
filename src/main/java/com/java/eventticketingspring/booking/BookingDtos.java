package com.java.eventticketingspring.booking;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class BookingDtos {

    private BookingDtos() {}

    public record PayRequest(@NotBlank @Size(max = 200) String paymentToken) {}

    public record BookingResponse(Long id, BookingStatus status, BigDecimal total, List<Long> seatIds, Instant createdAt) {}
}
