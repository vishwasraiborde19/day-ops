package com.dayops.aiagent;

import com.dayops.model.DraftStep;
import java.util.List;

/** Public contract of the AI module. Providers (stub, real LLM) sit behind it. */
public interface AiAgent {

    /**
     * Suggests milestones for a goal.
     *
     * @throws AiUnavailableException when the provider cannot answer in time, after retries
     */
    List<DraftStep> draftSteps(String goalTitle, String categoryName);
}
