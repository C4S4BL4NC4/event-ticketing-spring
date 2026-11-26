package com.java.eventticketingspring.seat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public final class SeatDtos {

    private SeatDtos() {}

    /** Creates seats {prefix}1 .. {prefix}{count}, e.g. prefix "A", count 3 -> A1, A2, A3. */
    public record CreateSeatsRequest(
            @NotBlank @Size(max = 20) String prefix,
            @NotNull @Min(1) @Max(500) Integer count,
            @NotNull @Positive BigDecimal price) {}

    public record SeatResponse(Long id, String label, BigDecimal price, SeatStatus status) {

        public static SeatResponse from(Seat s) {
            return new SeatResponse(s.getId(), s.getLabel(), s.getPrice(), s.getStatus());
        }
    }
}
