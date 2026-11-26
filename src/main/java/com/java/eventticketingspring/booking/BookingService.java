package com.java.eventticketingspring.booking;

import com.java.eventticketingspring.booking.BookingDtos.BookingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookings;

    public BookingService(BookingRepository bookings) {
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> myBookings(Long userId, Pageable pageable) {
        return bookings.findByUserId(userId, pageable).map(BookingResponse::from);
    }
}
