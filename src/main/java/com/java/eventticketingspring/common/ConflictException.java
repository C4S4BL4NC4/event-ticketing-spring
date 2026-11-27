package com.java.eventticketingspring.common;

import org.springframework.http.HttpStatus;

/** Request conflicts with current state, e.g. seat already held (HTTP 409). */
public class ConflictException extends ApiException {
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "conflict", "Conflict", message);
    }
}
