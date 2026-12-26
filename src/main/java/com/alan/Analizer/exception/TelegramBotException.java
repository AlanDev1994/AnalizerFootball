package com.alan.Analizer.exception;

import org.springframework.http.HttpStatus;

public class TelegramBotException extends RuntimeException {

    private final HttpStatus status;

    public TelegramBotException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public TelegramBotException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
