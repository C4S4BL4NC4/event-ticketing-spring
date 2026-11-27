package com.java.eventticketingspring.common;

import org.springframework.http.HttpStatus;

/** Requested resource does not exist (HTTP 404). */
public class NotFoundException extends ApiException {
    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "not-found", "Resource not found", message);
    }
}
