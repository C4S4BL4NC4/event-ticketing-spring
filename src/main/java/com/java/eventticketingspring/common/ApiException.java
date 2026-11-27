package com.java.eventticketingspring.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base class for expected, client-facing failures. The exception handler turns any subclass into an
 * RFC 7807 problem document, so adding a new error type needs no new handler.
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String type;
    private final String title;

    protected ApiException(HttpStatus status, String type, String title, String detail) {
        super(detail);
        this.status = status;
        this.type = type;
        this.title = title;
    }
}
