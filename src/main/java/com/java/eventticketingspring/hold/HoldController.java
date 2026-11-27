package com.java.eventticketingspring.hold;

import com.java.eventticketingspring.auth.CurrentUserId;
import com.java.eventticketingspring.hold.HoldDtos.CreateHoldRequest;
import com.java.eventticketingspring.hold.HoldDtos.HoldResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Holds", description = "Customers reserve a seat for 10 minutes before paying")
public class HoldController {

    private final HoldService holds;
    private final HoldMapper mapper;

    @Operation(summary = "Hold a seat for 10 minutes",
            description = "Returns 409 if the seat is already held or booked. Safe under concurrent requests: exactly one customer wins.")
    @PostMapping("/events/{eventId}/holds")
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse hold(@CurrentUserId Long userId, @PathVariable Long eventId, @Valid @RequestBody CreateHoldRequest request) {
        return mapper.toResponse(holds.hold(userId, eventId, request.seatId()));
    }

    @DeleteMapping("/holds/{holdId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@CurrentUserId Long userId, @PathVariable Long holdId) {
        holds.release(userId, holdId);
    }
}
