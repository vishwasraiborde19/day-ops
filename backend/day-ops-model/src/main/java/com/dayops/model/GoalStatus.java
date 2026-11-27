package com.dayops.model;

/** How a goal is doing compared with its plan. The label is the encouraging text shown to users. */
public enum GoalStatus {
    ON_TRACK("On track"),
    AT_RISK("Almost there, keep going"),
    BEHIND("Needs a boost"),
    DONE("Done!");

    private final String label;

    GoalStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
