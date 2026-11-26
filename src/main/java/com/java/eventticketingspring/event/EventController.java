package com.java.eventticketingspring.event;

import com.java.eventticketingspring.common.PageResponse;
import com.java.eventticketingspring.event.EventDtos.CreateEventRequest;
import com.java.eventticketingspring.event.EventDtos.EventResponse;
import com.java.eventticketingspring.seat.SeatDtos.CreateSeatsRequest;
import com.java.eventticketingspring.seat.SeatDtos.SeatResponse;
import com.java.eventticketingspring.seat.SeatService;
import com.java.eventticketingspring.seat.SeatStatus;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Events & seats",
        description = "Organizers create events and seats; everyone signed in can browse")
public class EventController {

    private final EventService events;
    private final SeatService seats;

    public EventController(EventService events, SeatService seats) {
        this.events = events;
        this.seats = seats;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ORGANIZER')")
    public EventResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateEventRequest request) {
        return EventResponse.from(events.create(userId(jwt), request));
    }

    @GetMapping
    public PageResponse<EventResponse> search(
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "startsAt") Pageable pageable) {
        return PageResponse.of(events.search(q, pageable), EventResponse::from);
    }

    @GetMapping("/{id}")
    public EventResponse get(@PathVariable Long id) {
        return EventResponse.from(events.get(id));
    }

    @PostMapping("/{id}/seats")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ORGANIZER')")
    public List<SeatResponse> addSeats(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody CreateSeatsRequest request) {
        return seats.create(id, userId(jwt), request).stream().map(SeatResponse::from).toList();
    }

    @GetMapping("/{id}/seats")
    public PageResponse<SeatResponse> listSeats(
            @PathVariable Long id,
            @RequestParam(required = false) SeatStatus status,
            @PageableDefault(size = 50, sort = "id") Pageable pageable) {
        return PageResponse.of(seats.list(id, status, pageable), SeatResponse::from);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
