package com.java.eventticketingspring.seat;

import com.java.eventticketingspring.event.EventService;
import com.java.eventticketingspring.seat.SeatDtos.CreateSeatsRequest;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeatService {

    private final SeatRepository seats;
    private final EventService events;

    public SeatService(SeatRepository seats, EventService events) {
        this.seats = seats;
        this.events = events;
    }

    @Transactional
    public List<Seat> create(Long eventId, Long organizerId, CreateSeatsRequest req) {
        events.getOwned(eventId, organizerId);
        String prefix = req.prefix().trim();
        List<Seat> created = IntStream.rangeClosed(1, req.count())
                .mapToObj(i -> new Seat(eventId, prefix + i, req.price()))
                .toList();
        // Flush now so a duplicate label (UNIQUE event_id,label) surfaces here as a 409.
        return seats.saveAllAndFlush(created);
    }

    @Transactional(readOnly = true)
    public Page<Seat> list(Long eventId, SeatStatus status, Pageable pageable) {
        events.get(eventId); // 404 if the event does not exist
        return status == null
                ? seats.findByEventId(eventId, pageable)
                : seats.findByEventIdAndStatus(eventId, status, pageable);
    }
}
