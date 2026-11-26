package com.java.eventticketingspring.event;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {

    Page<Event> findByStatusAndNameContainingIgnoreCase(EventStatus status, String name, Pageable pageable);
}
