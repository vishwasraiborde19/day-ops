package com.dayops.service.impl;

import com.dayops.model.GoalStatus;
import com.dayops.model.Step;
import com.dayops.model.Task;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatusRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private final StatusRule rule = new StatusRule(0.10, 0.30);

    /** Goal runs 20 days; "today" is `daysIn` days after the start. */
    private Task task(int daysIn, LocalDate target, int totalSteps, int doneSteps) {
        Task task = new Task("t1", "u1", "c1", "Goal", null, target, null, TODAY.minusDays(daysIn), Instant.now());
        for (int i = 0; i < totalSteps; i++) {
            Step step = new Step("s" + i, "Step " + i, null);
            if (i < doneSteps) {
                step.markDone(Instant.now());
            }
            task.steps().add(step);
        }
        task.refreshStatus();
        return task;
    }

    @Test
    void halfwayThroughScheduleWithHalfTheStepsDoneIsOnTrack() {
        Task task = task(10, TODAY.plusDays(10), 4, 2);
        assertThat(rule.plannedProgress(task, TODAY)).isEqualTo(0.5);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.ON_TRACK);
    }

    @Test
    void smallGapIsStillOnTrack() {
        // planned 0.5, actual 0.4 -> gap 0.1, within tolerance
        Task task = task(10, TODAY.plusDays(10), 5, 2);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.ON_TRACK);
    }

    @Test
    void mediumGapIsAtRisk() {
        // planned 0.5, actual 0.25 -> gap 0.25
        Task task = task(10, TODAY.plusDays(10), 4, 1);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.AT_RISK);
    }

    @Test
    void bigGapIsBehind() {
        // planned 0.75, actual 0 -> gap 0.75
        Task task = task(15, TODAY.plusDays(5), 4, 0);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.BEHIND);
    }

    @Test
    void aheadOfScheduleIsOnTrack() {
        Task task = task(2, TODAY.plusDays(18), 4, 3);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.ON_TRACK);
    }

    @Test
    void completedGoalIsDoneEvenWhenLate() {
        Task task = task(30, TODAY.minusDays(10), 4, 1);
        task.markDone(Instant.now());
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.DONE);
    }

    @Test
    void pastDeadlineWithOpenWorkIsBehind() {
        Task task = task(30, TODAY.minusDays(10), 4, 2);
        assertThat(rule.plannedProgress(task, TODAY)).isEqualTo(1.0);
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.BEHIND);
    }

    @Test
    void goalWithoutTargetDateHasNoPlanAndIsOnTrack() {
        Task task = task(5, null, 4, 0);
        assertThat(rule.plannedProgress(task, TODAY)).isNull();
        assertThat(rule.statusOf(task, TODAY)).isEqualTo(GoalStatus.ON_TRACK);
    }

    @Test
    void thresholdsAreConfigurable() {
        Task task = task(10, TODAY.plusDays(10), 4, 1); // gap 0.25
        assertThat(new StatusRule(0.30, 0.50).statusOf(task, TODAY)).isEqualTo(GoalStatus.ON_TRACK);
        assertThat(new StatusRule(0.0, 0.10).statusOf(task, TODAY)).isEqualTo(GoalStatus.BEHIND);
    }

    @Test
    void rejectsInconsistentThresholds() {
        assertThatThrownBy(() -> new StatusRule(0.5, 0.1)).isInstanceOf(IllegalArgumentException.class);
    }
}
