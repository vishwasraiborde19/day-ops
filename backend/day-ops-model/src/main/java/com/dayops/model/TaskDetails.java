package com.dayops.model;

import java.time.LocalDate;

/**
 * Input for creating or updating a task. {@code startDate} defaults to today on create and is
 * left unchanged on update when null.
 */
public record TaskDetails(String categoryId, String title, String description, LocalDate startDate,
                          LocalDate targetDate, Integer estimateMinutes) {
}
