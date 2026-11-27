package com.dayops.model;

import java.time.Instant;

/** One milestone of a task. Order within the task is the list order. */
public final class Step {

    private final String id;
    private String title;
    private Integer estimateMinutes;
    private boolean done;
    private Instant doneAt;

    public Step(String id, String title, Integer estimateMinutes) {
        this.id = id;
        this.title = title;
        this.estimateMinutes = estimateMinutes;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public Integer estimateMinutes() {
        return estimateMinutes;
    }

    public boolean done() {
        return done;
    }

    public Instant doneAt() {
        return doneAt;
    }

    public void edit(String newTitle, Integer newEstimateMinutes) {
        this.title = newTitle;
        this.estimateMinutes = newEstimateMinutes;
    }

    public void markDone(Instant at) {
        this.done = true;
        this.doneAt = at;
    }

    public Step copy() {
        Step copy = new Step(id, title, estimateMinutes);
        copy.done = done;
        copy.doneAt = doneAt;
        return copy;
    }
}
