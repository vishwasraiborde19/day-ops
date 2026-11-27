package com.dayops.kernel;

/** The request clashes with existing state (duplicate name, non-empty category, ...). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
