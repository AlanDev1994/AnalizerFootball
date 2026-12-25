package com.alan.Analizer.exception;

import org.springframework.http.HttpStatus;

public class ApiFootballException extends RuntimeException {

    private final HttpStatus status;

    public ApiFootballException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public ApiFootballException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
