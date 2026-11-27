package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import java.util.List;
import java.util.Set;
import org.mapstruct.Mapper;

@Mapper
public interface BookingMapper {

    /** Call inside a transaction: {@code seatIds} is a lazy collection. */
    BookingResponse toResponse(Booking booking);

    /** Set -> List with a stable order, used by MapStruct for the seatIds field. */
    default List<Long> sorted(Set<Long> ids) {
        return ids.stream().sorted().toList();
    }
}
