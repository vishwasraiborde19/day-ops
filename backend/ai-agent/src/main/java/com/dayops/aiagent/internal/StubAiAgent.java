package com.dayops.aiagent.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.model.DraftStep;

import java.util.List;
import java.util.Locale;

/** Deterministic stand-in for a real model: keyword-based plans, no network. */
public class StubAiAgent implements AiAgent {

    private final boolean simulateOutage;

    public StubAiAgent(boolean simulateOutage) {
        this.simulateOutage = simulateOutage;
    }

    @Override
    public List<DraftStep> draftSteps(String goalTitle, String categoryName) {
        if (simulateOutage) {
            throw new IllegalStateException("Simulated AI outage");
        }
        String text = (goalTitle + " " + categoryName).toLowerCase(Locale.ROOT);
        if (text.contains("python") || text.contains("learn") || text.contains("course")) {
            return List.of(
                    new DraftStep("Set up your tools and a first 'hello world'", 30),
                    new DraftStep("Learn the basics: variables, loops and functions", 120),
                    new DraftStep("Practice with 10 small exercises", 90),
                    new DraftStep("Build a small project you care about", 180),
                    new DraftStep("Review what you learned and plan the next topic", 30));
        }
        if (text.contains("run") || text.contains("fit") || text.contains("health") || text.contains("walk")) {
            return List.of(
                    new DraftStep("Pick your goal and a realistic weekly schedule", 20),
                    new DraftStep("Do your first easy session", 30),
                    new DraftStep("Repeat 3 sessions this week", 90),
                    new DraftStep("Increase effort a little and check how you feel", 40),
                    new DraftStep("Celebrate and set the next target", 15));
        }
        if (text.contains("save") || text.contains("budget") || text.contains("financ") || text.contains("money")) {
            return List.of(
                    new DraftStep("Write down your income and monthly costs", 45),
                    new DraftStep("Set a target amount and date", 20),
                    new DraftStep("Automate a small regular transfer", 20),
                    new DraftStep("Review progress at the end of the month", 30));
        }
        return List.of(
                new DraftStep("Describe what 'done' looks like", 15),
                new DraftStep("Break the goal into the smallest first action", 20),
                new DraftStep("Do the first action", 45),
                new DraftStep("Review progress and adjust the plan", 20));
    }
}
