package com.java.eventticketingspring.hold;

import com.java.eventticketingspring.common.ConflictException;
import com.java.eventticketingspring.common.ForbiddenException;
import com.java.eventticketingspring.common.NotFoundException;
import com.java.eventticketingspring.event.Event;
import com.java.eventticketingspring.event.EventService;
import com.java.eventticketingspring.event.EventStatus;
import com.java.eventticketingspring.seat.Seat;
import com.java.eventticketingspring.seat.SeatRepository;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HoldService {

    private final SeatRepository seats;
    private final SeatHoldRepository holds;
    private final EventService events;
    private final HoldExpiryService expiry;
    private final Clock clock;
    private final Duration ttl;

    public HoldService(SeatRepository seats, SeatHoldRepository holds, EventService events, HoldExpiryService expiry,
                       Clock clock, @Value("${app.holds.ttl-minutes:10}") long ttlMinutes) {
        this.seats = seats;
        this.holds = holds;
        this.events = events;
        this.expiry = expiry;
        this.clock = clock;
        this.ttl = Duration.ofMinutes(ttlMinutes);
    }

    /**
     * Reserves a seat for the customer for the hold TTL. Concurrency safety comes from the atomic
     * {@link SeatRepository#claim} statement; the partial unique index on seat_holds is the backstop.
     */
    @Transactional
    public SeatHold hold(Long userId, Long eventId, Long seatId) {
        Event event = events.get(eventId);
        if (event.getStatus() != EventStatus.ACTIVE) {
            throw new ConflictException("Event is not open for booking.");
        }
        Seat seat = seats.findById(seatId)
                .filter(s -> s.getEventId().equals(eventId))
                .orElseThrow(() -> new NotFoundException("Seat " + seatId + " not found for event " + eventId + "."));

        // Lazy expiry: if the seat's previous hold is overdue, free it now instead of waiting for the sweeper.
        expiry.expireIfStale(seat.getId());

        if (seats.claim(seat.getId()) == 0) {
            throw new ConflictException("Seat " + seat.getLabel() + " is not available.");
        }
        return holds.saveAndFlush(new SeatHold(seat.getId(), userId, clock.instant().plus(ttl)));
    }

    /** Customer gives the seat back before paying. */
    @Transactional
    public void release(Long userId, Long holdId) {
        SeatHold hold = holds.findById(holdId)
                .orElseThrow(() -> new NotFoundException("Hold " + holdId + " not found."));
        if (!hold.getUserId().equals(userId)) {
            throw new ForbiddenException("You can only release your own holds.");
        }
        if (hold.getStatus() != HoldStatus.ACTIVE) {
            throw new ConflictException("Hold is no longer active.");
        }
        hold.setStatus(HoldStatus.RELEASED);
        holds.saveAndFlush(hold);
        seats.release(hold.getSeatId());
    }
}
