package com.java.eventticketingspring.seat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    Page<Seat> findByEventId(Long eventId, Pageable pageable);

    Page<Seat> findByEventIdAndStatus(Long eventId, SeatStatus status, Pageable pageable);

    /**
     * Atomic compare-and-set: AVAILABLE -> HELD in ONE statement. PostgreSQL row-locks the seat,
     * so of N concurrent callers exactly one sees 1 row updated; the rest block, re-check the
     * WHERE clause against the committed row, and get 0. No read-then-write race window.
     *
     * @return 1 if this caller claimed the seat, 0 if it was not available
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Seat s set s.status = com.java.eventticketingspring.seat.SeatStatus.HELD, s.version = s.version + 1 "
            + "where s.id = :id and s.status = com.java.eventticketingspring.seat.SeatStatus.AVAILABLE")
    int claim(@Param("id") Long id);

    /** HELD -> AVAILABLE (hold cancelled or expired). No-op if the seat is not HELD. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Seat s set s.status = com.java.eventticketingspring.seat.SeatStatus.AVAILABLE, s.version = s.version + 1 "
            + "where s.id = :id and s.status = com.java.eventticketingspring.seat.SeatStatus.HELD")
    int release(@Param("id") Long id);

    /** HELD -> BOOKED when payment succeeds. Returns 0 if the seat was not HELD (invariant violation). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Seat s set s.status = com.java.eventticketingspring.seat.SeatStatus.BOOKED, s.version = s.version + 1 "
            + "where s.id = :id and s.status = com.java.eventticketingspring.seat.SeatStatus.HELD")
    int book(@Param("id") Long id);

    /** Bulk version of {@link #release}, used by the expiry sweeper. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Seat s set s.status = com.java.eventticketingspring.seat.SeatStatus.AVAILABLE, s.version = s.version + 1 "
            + "where s.id in :ids and s.status = com.java.eventticketingspring.seat.SeatStatus.HELD")
    int releaseAll(@Param("ids") java.util.Collection<Long> ids);
}
