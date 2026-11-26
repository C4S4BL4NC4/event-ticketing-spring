package com.java.eventticketingspring.hold;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Holds", description = "Customers reserve a seat for 10 minutes before paying")
@PreAuthorize("hasRole('CUSTOMER')")
public class HoldController {

    public record CreateHoldRequest(@NotNull Long seatId) {}

    public record HoldResponse(Long id, Long seatId, Instant expiresAt, HoldStatus status) {
        static HoldResponse from(SeatHold h) {
            return new HoldResponse(h.getId(), h.getSeatId(), h.getExpiresAt(), h.getStatus());
        }
    }

    private final HoldService holds;

    public HoldController(HoldService holds) {
        this.holds = holds;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "Hold a seat for 10 minutes",
            description = "Returns 409 if the seat is already held or booked. Safe under concurrent requests: exactly one customer wins.")
    @PostMapping("/events/{eventId}/holds")
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse hold(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long eventId, @Valid @RequestBody CreateHoldRequest request) {
        return HoldResponse.from(holds.hold(Long.valueOf(jwt.getSubject()), eventId, request.seatId()));
    }

    @DeleteMapping("/holds/{holdId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@AuthenticationPrincipal Jwt jwt, @PathVariable Long holdId) {
        holds.release(Long.valueOf(jwt.getSubject()), holdId);
    }
}
