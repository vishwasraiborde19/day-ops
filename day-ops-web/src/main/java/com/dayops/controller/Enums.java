package com.dayops.controller;

import com.dayops.model.exception.BadRequestException;

/** Reads enum values sent as text (path segments, JSON strings) and answers 400 for unknown ones. */
final class Enums {

    private Enums() {
    }

    static <E extends Enum<E>> E parse(Class<E> type, String value) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown " + type.getSimpleName() + ": " + value);
        }
    }
}
