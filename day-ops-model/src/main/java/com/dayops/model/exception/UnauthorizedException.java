package com.dayops.model.exception;

/** Authentication failed. The message must never reveal which part was wrong. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
