package com.dayops.model;

/** One step suggested for today, with enough context to display it. */
public record TodayItem(String taskId, String taskTitle, String categoryId, String categoryName,
                        String stepId, String stepTitle, Integer estimateMinutes) {
}
