package com.dayops.model;

/** Input for creating or updating a step. */
public record StepInput(String title, Integer estimateMinutes) {
}
