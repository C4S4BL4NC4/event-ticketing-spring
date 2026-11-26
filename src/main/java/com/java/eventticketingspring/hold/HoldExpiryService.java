package com.java.eventticketingspring.hold;

import com.java.eventticketingspring.seat.SeatRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Releases seats whose hold ran out of time. Safe to call at any moment and from several instances. */
@Service
public class HoldExpiryService {

    private final SeatHoldRepository holds;
    private final SeatRepository seats;
    private final Clock clock;

    public HoldExpiryService(SeatHoldRepository holds, SeatRepository seats, Clock clock) {
        this.holds = holds;
        this.seats = seats;
        this.clock = clock;
    }

    /** Sweeps all overdue holds. Hold flip and seat release happen in one transaction. */
    @Transactional
    public int expireStaleHolds() {
        List<Long> seatIds = holds.expireAllStale(clock.instant());
        if (!seatIds.isEmpty()) {
            seats.releaseAll(seatIds);
        }
        return seatIds.size();
    }

    /** Frees one seat if its hold is overdue, so it can be re-held before the next sweep. */
    @Transactional
    public boolean expireIfStale(Long seatId) {
        List<Long> expired = holds.expireStaleForSeat(seatId, clock.instant());
        if (expired.isEmpty()) {
            return false;
        }
        seats.releaseAll(expired);
        return true;
    }
}
