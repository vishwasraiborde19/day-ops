package com.dayops.kernel;

/** The requested thing does not exist (or must look like it does not exist to this caller). */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
