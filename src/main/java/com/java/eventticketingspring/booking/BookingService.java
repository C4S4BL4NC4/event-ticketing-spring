package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookings;
    private final BookingMapper mapper;

    @Transactional(readOnly = true)
    public Page<BookingResponse> myBookings(Long userId, Pageable pageable) {
        return bookings.findByUserId(userId, pageable).map(mapper::toResponse);
    }
}
