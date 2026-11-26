package com.java.eventticketingspring.common;

/** Authenticated user is not allowed to act on this resource (HTTP 403). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
