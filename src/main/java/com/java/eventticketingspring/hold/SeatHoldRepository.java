package com.java.eventticketingspring.hold;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatHoldRepository extends JpaRepository<SeatHold, Long> {

    long countBySeatIdAndStatus(Long seatId, HoldStatus status);
}
