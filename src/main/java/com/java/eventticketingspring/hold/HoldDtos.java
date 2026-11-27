package com.java.eventticketingspring.hold;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public final class HoldDtos {

    private HoldDtos() {}

    public record CreateHoldRequest(@NotNull Long seatId) {}

    public record HoldResponse(Long id, Long seatId, Instant expiresAt, HoldStatus status) {}
}
