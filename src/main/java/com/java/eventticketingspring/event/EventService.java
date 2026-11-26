package com.java.eventticketingspring.event;

import com.java.eventticketingspring.common.ForbiddenException;
import com.java.eventticketingspring.common.NotFoundException;
import com.java.eventticketingspring.event.EventDtos.CreateEventRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {

    private final EventRepository events;

    public EventService(EventRepository events) {
        this.events = events;
    }

    @Transactional
    public Event create(Long organizerId, CreateEventRequest req) {
        return events.save(new Event(organizerId, req.name().trim(), req.venue().trim(), req.startsAt()));
    }

    @Transactional(readOnly = true)
    public Page<Event> search(String query, Pageable pageable) {
        return events.findByStatusAndNameContainingIgnoreCase(EventStatus.ACTIVE, query == null ? "" : query.trim(), pageable);
    }

    @Transactional(readOnly = true)
    public Event get(Long id) {
        return events.findById(id).orElseThrow(() -> new NotFoundException("Event " + id + " not found."));
    }

    /** Loads the event and verifies the caller is the organizer who owns it. */
    @Transactional(readOnly = true)
    public Event getOwned(Long eventId, Long organizerId) {
        Event event = get(eventId);
        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("You can only manage your own events.");
        }
        return event;
    }
}
