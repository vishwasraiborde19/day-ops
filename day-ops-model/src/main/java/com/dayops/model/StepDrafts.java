package com.dayops.model;


import java.util.List;

/** Suggested steps plus where they came from and an optional friendly notice for the user. */
public record StepDrafts(DraftSource source, List<DraftStep> drafts, String notice) {
}
