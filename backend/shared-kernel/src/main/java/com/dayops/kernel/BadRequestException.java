package com.dayops.kernel;

/** The input is invalid in a way bean validation cannot express. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
