package com.dayops.plancuration;

import com.dayops.model.StepDrafts;
import com.dayops.model.DraftStep;
import com.dayops.model.Task;

import java.util.List;

/** Turns a goal into draft steps (AI, cache or template) and saves only what the user accepts. */
public interface PlanCurationService {

    /** Never saves anything. Never fails because the AI is down. */
    StepDrafts draftSteps(String ownerId, String taskId);

    /** Adds the accepted (possibly edited) drafts to the task as real steps. */
    Task acceptDrafts(String ownerId, String taskId, List<DraftStep> accepted);
}
