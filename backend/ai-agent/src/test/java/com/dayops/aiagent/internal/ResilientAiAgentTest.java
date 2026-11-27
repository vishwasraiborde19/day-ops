package com.dayops.aiagent.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.aiagent.AiUnavailableException;
import com.dayops.model.DraftStep;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResilientAiAgentTest {

    @Test
    void retriesTransientFailuresAndThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        AiAgent flaky = (goal, category) -> {
            if (calls.incrementAndGet() < 3) {
                throw new IllegalStateException("temporary");
            }
            return List.of(new DraftStep("ok", 5));
        };
        try (ResilientAiAgent agent = new ResilientAiAgent(flaky, Duration.ofSeconds(2), 3, Duration.ofMillis(5))) {
            assertThat(agent.draftSteps("g", "c")).hasSize(1);
            assertThat(calls.get()).isEqualTo(3);
        }
    }

    @Test
    void givesUpAfterTheConfiguredAttempts() {
        AtomicInteger calls = new AtomicInteger();
        AiAgent down = (goal, category) -> {
            calls.incrementAndGet();
            throw new IllegalStateException("down");
        };
        try (ResilientAiAgent agent = new ResilientAiAgent(down, Duration.ofSeconds(2), 3, Duration.ofMillis(5))) {
            assertThatThrownBy(() -> agent.draftSteps("g", "c")).isInstanceOf(AiUnavailableException.class);
            assertThat(calls.get()).isEqualTo(3);
        }
    }

    @Test
    void aSlowProviderIsCutOffByTheTimeout() {
        AiAgent slow = (goal, category) -> {
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return List.of();
        };
        try (ResilientAiAgent agent = new ResilientAiAgent(slow, Duration.ofMillis(50), 1, Duration.ofMillis(5))) {
            long start = System.nanoTime();
            assertThatThrownBy(() -> agent.draftSteps("g", "c")).isInstanceOf(AiUnavailableException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
        }
    }

    @Test
    void theStubGivesDifferentPlansForDifferentGoals() {
        StubAiAgent stub = new StubAiAgent(false);
        assertThat(stub.draftSteps("Learn Python", "Learning")).hasSizeGreaterThanOrEqualTo(4);
        assertThat(stub.draftSteps("Run a 5k", "Health")).extracting(DraftStep::title)
                .noneMatch(t -> t.contains("hello world"));
    }

    @Test
    void theStubCanSimulateAnOutage() {
        assertThatThrownBy(() -> new StubAiAgent(true).draftSteps("g", "c")).isInstanceOf(IllegalStateException.class);
    }
}
