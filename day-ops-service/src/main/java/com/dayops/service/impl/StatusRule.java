package com.dayops.service.impl;

import com.dayops.model.GoalStatus;
import com.dayops.model.Task;
import com.dayops.model.TaskStatus;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Decides how a goal is doing: planned progress is the share of the schedule that has passed,
 * actual progress is the share of steps done. The gap between them sets the status.
 * Thresholds come from configuration, not code.
 */
public final class StatusRule {

    private final double onTrackTolerance;
    private final double atRiskTolerance;

    public StatusRule(double onTrackTolerance, double atRiskTolerance) {
        if (onTrackTolerance < 0 || atRiskTolerance < onTrackTolerance) {
            throw new IllegalArgumentException("Need 0 <= onTrackTolerance <= atRiskTolerance");
        }
        this.onTrackTolerance = onTrackTolerance;
        this.atRiskTolerance = atRiskTolerance;
    }

    /** Share of the schedule elapsed (0..1), or null when the goal has no target date. */
    public Double plannedProgress(Task task, LocalDate today) {
        if (task.targetDate() == null) {
            return null;
        }
        long total = ChronoUnit.DAYS.between(task.startDate(), task.targetDate());
        if (total <= 0) {
            return today.isBefore(task.targetDate()) ? 0.0 : 1.0;
        }
        long elapsed = ChronoUnit.DAYS.between(task.startDate(), today);
        return Math.max(0.0, Math.min(1.0, (double) elapsed / total));
    }

    public GoalStatus statusOf(Task task, LocalDate today) {
        if (task.status() == TaskStatus.DONE) {
            return GoalStatus.DONE;
        }
        Double planned = plannedProgress(task, today);
        if (planned == null) {
            return GoalStatus.ON_TRACK;
        }
        double gap = planned - task.progress();
        if (gap <= onTrackTolerance) {
            return GoalStatus.ON_TRACK;
        }
        return gap <= atRiskTolerance ? GoalStatus.AT_RISK : GoalStatus.BEHIND;
    }
}
