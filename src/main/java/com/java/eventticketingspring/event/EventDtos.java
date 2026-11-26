package com.java.eventticketingspring.event;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class EventDtos {

    private EventDtos() {}

    public record CreateEventRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 200) String venue,
            @NotNull @Future Instant startsAt) {}

    public record EventResponse(
            Long id, Long organizerId, String name, String venue, Instant startsAt, EventStatus status) {

        public static EventResponse from(Event e) {
            return new EventResponse(e.getId(), e.getOrganizerId(), e.getName(), e.getVenue(), e.getStartsAt(), e.getStatus());
        }
    }
}
