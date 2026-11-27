package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.auth.CurrentUserId;
import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import com.java.eventticketingspring.booking.BookingDtos.PayRequest;
import com.java.eventticketingspring.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Bookings", description = "Pay for a hold and list your bookings")
public class BookingController {

    private final CheckoutService checkout;
    private final BookingService bookings;

    /**
     * Pays for a hold and confirms the booking. Safe to retry: repeating the request with the same
     * Idempotency-Key returns the original booking and does not charge again.
     */
    @Operation(summary = "Pay for a hold and confirm the booking",
            description = "Idempotent: repeating the request with the same Idempotency-Key returns the original booking "
                    + "(header `Idempotent-Replayed: true`) and never charges twice. Payment token `tok_decline` simulates a "
                    + "declined card (402); everything is rolled back and the hold stays active.")
    @PostMapping("/holds/{holdId}/pay")
    public ResponseEntity<BookingResponse> pay(
            @CurrentUserId Long userId,
            @PathVariable Long holdId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody PayRequest request) {
        CheckoutService.Result result = checkout.pay(userId, holdId, idempotencyKey, request.paymentToken());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.CREATED);
        if (result.replayed()) {
            response.header("Idempotent-Replayed", "true");
        }
        return response.body(result.booking());
    }

    @GetMapping("/bookings/me")
    public PageResponse<BookingResponse> myBookings(
            @CurrentUserId Long userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(bookings.myBookings(userId, pageable));
    }
}
