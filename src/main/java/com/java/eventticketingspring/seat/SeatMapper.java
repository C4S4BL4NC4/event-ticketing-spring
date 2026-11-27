package com.java.eventticketingspring.seat;

import com.java.eventticketingspring.seat.SeatDtos.SeatResponse;
import org.mapstruct.Mapper;

@Mapper
public interface SeatMapper {

    SeatResponse toResponse(Seat seat);
}
