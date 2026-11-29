package com.dayops.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A major goal with an ordered list of steps. Progress is derived from the steps. */
public final class Task {

    private final String id;
    private final String ownerId;
    private String categoryId;
    private String title;
    private String description;
    private LocalDate targetDate;
    private Integer estimateMinutes;
    private TaskStatus status = TaskStatus.NOT_STARTED;
    private LocalDate startDate;
    private final Instant createdAt;
    private Instant completedAt;
    private final List<Step> steps = new ArrayList<>();

    public Task(String id, String ownerId, String categoryId, String title, String description,
                LocalDate targetDate, Integer estimateMinutes, LocalDate startDate, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.categoryId = categoryId;
        this.title = title;
        this.description = description;
        this.targetDate = targetDate;
        this.estimateMinutes = estimateMinutes;
        this.startDate = startDate;
        this.createdAt = createdAt;
    }

    public String id() {
        return id;
    }

    public String ownerId() {
        return ownerId;
    }

    public String categoryId() {
        return categoryId;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public LocalDate targetDate() {
        return targetDate;
    }

    public Integer estimateMinutes() {
        return estimateMinutes;
    }

    public TaskStatus status() {
        return status;
    }

    public LocalDate startDate() {
        return startDate;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant completedAt() {
        return completedAt;
    }

    /** Live list; callers outside the planning module only ever receive copies from the repository. */
    public List<Step> steps() {
        return steps;
    }

    /** A null {@code startDate} keeps the current one. */
    public void update(String categoryId, String title, String description, LocalDate startDate,
                       LocalDate targetDate, Integer estimateMinutes) {
        this.categoryId = categoryId;
        this.title = title;
        this.description = description;
        if (startDate != null) {
            this.startDate = startDate;
        }
        this.targetDate = targetDate;
        this.estimateMinutes = estimateMinutes;
    }

    public void markDone(Instant at) {
        this.status = TaskStatus.DONE;
        this.completedAt = at;
    }

    /** Recomputes NOT_STARTED / IN_PROGRESS from the steps unless the task is explicitly done. */
    public void refreshStatus() {
        if (status == TaskStatus.DONE) {
            return;
        }
        status = steps.stream().anyMatch(Step::done) ? TaskStatus.IN_PROGRESS : TaskStatus.NOT_STARTED;
    }

    /** Reopens a finished task, for example when new steps are added to it. */
    public void reopen() {
        this.status = TaskStatus.NOT_STARTED;
        this.completedAt = null;
        refreshStatus();
    }

    /** 0.0 to 1.0. A finished task is always 1.0. */
    public double progress() {
        if (status == TaskStatus.DONE) {
            return 1.0;
        }
        if (steps.isEmpty()) {
            return 0.0;
        }
        long done = steps.stream().filter(Step::done).count();
        return (double) done / steps.size();
    }

    public Task copy() {
        Task copy = new Task(id, ownerId, categoryId, title, description, targetDate, estimateMinutes,
                startDate, createdAt);
        copy.status = status;
        copy.completedAt = completedAt;
        steps.forEach(step -> copy.steps.add(step.copy()));
        return copy;
    }
}
