package com.java.eventticketingspring.common;

import org.springframework.http.HttpStatus;

/** Authenticated user is not allowed to act on this resource (HTTP 403). */
public class ForbiddenException extends ApiException {
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "forbidden", "Forbidden", message);
    }
}
