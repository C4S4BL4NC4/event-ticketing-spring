package com.java.eventticketingspring.hold;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatHoldRepository extends JpaRepository<SeatHold, Long> {

    long countBySeatIdAndStatus(Long seatId, HoldStatus status);

    /**
     * Marks every overdue ACTIVE hold EXPIRED in one atomic statement and returns the affected seat ids.
     * The status guard means a hold that was just paid for (CONVERTED) or released is never touched.
     */
    @Query(value = "update seat_holds set status = 'EXPIRED' "
            + "where status = 'ACTIVE' and expires_at <= :now returning seat_id", nativeQuery = true)
    List<Long> expireAllStale(@Param("now") Instant now);

    /**
     * ACTIVE -> CONVERTED (paid) in one atomic statement, only if the hold has not expired.
     * Races with the expiry sweeper are settled by the row lock: whichever statement runs first wins.
     *
     * @return 1 if the hold was converted, 0 if it was expired, released or already converted
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update seat_holds set status = 'CONVERTED' "
            + "where id = :id and status = 'ACTIVE' and expires_at > :now", nativeQuery = true)
    int convert(@Param("id") Long id, @Param("now") Instant now);

    /** Same as {@link #expireAllStale} but limited to one seat (used lazily when someone tries to hold it). */
    @Query(value = "update seat_holds set status = 'EXPIRED' "
            + "where seat_id = :seatId and status = 'ACTIVE' and expires_at <= :now returning seat_id", nativeQuery = true)
    List<Long> expireStaleForSeat(@Param("seatId") Long seatId, @Param("now") Instant now);
}
