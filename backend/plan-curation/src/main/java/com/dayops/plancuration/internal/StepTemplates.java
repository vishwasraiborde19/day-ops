package com.dayops.plancuration.internal;

import com.dayops.model.DraftStep;

import java.util.List;

/** Built-in plans used when neither the AI nor its cache can help. */
final class StepTemplates {

    private StepTemplates() {
    }

    static List<DraftStep> forGoal(String goalTitle) {
        return List.of(
                new DraftStep("Write down what 'done' looks like for: " + goalTitle, 15),
                new DraftStep("Decide the smallest first action", 15),
                new DraftStep("Do the first action", 45),
                new DraftStep("Check your progress and adjust", 20));
    }
}
