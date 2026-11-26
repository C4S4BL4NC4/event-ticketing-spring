package com.java.eventticketingspring.seat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    Page<Seat> findByEventId(Long eventId, Pageable pageable);

    Page<Seat> findByEventIdAndStatus(Long eventId, SeatStatus status, Pageable pageable);
}
