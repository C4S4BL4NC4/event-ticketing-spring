package com.java.eventticketingspring.event;

import com.java.eventticketingspring.event.EventDtos.EventResponse;
import org.mapstruct.Mapper;

@Mapper
public interface EventMapper {

    EventResponse toResponse(Event event);
}
