package com.dayops.model;


import java.time.LocalDate;
import java.util.List;

/**
 * One goal on the timeline. When {@code visibility} is STATUS_ONLY the title is masked and
 * category and steps are left out.
 */
public record TimelineGoal(String taskId,
                           String title,
                           String categoryName,
                           LocalDate startDate,
                           LocalDate targetDate,
                           Double plannedProgress,
                           double actualProgress,
                           GoalStatus status,
                           String statusLabel,
                           Visibility visibility,
                           List<TimelineStep> steps) {

    /** A step as shown inside a goal's detail. */
    public record TimelineStep(String id, String title, boolean done) {
    }
}
