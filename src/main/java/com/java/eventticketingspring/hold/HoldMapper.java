package com.java.eventticketingspring.hold;

import com.java.eventticketingspring.hold.HoldDtos.HoldResponse;
import org.mapstruct.Mapper;

@Mapper
public interface HoldMapper {

    HoldResponse toResponse(SeatHold hold);
}
