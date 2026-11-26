package com.java.eventticketingspring.common;

/** Request conflicts with current state, e.g. seat already held (HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
