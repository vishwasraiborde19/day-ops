package com.dayops.model;

/** A suggested step. Nothing is saved until the user accepts it. */
public record DraftStep(String title, Integer estimateMinutes) {
}
