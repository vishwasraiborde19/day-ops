package com.dayops.aiagent.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.aiagent.AiUnavailableException;
import com.dayops.model.DraftStep;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** Adds a per-call timeout and retries around any provider; turns every failure into AiUnavailableException. */
public class ResilientAiAgent implements AiAgent, AutoCloseable {

    private final AiAgent delegate;
    private final Duration timeout;
    private final Retry retry;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ResilientAiAgent(AiAgent delegate, Duration timeout, int maxAttempts, Duration retryWait) {
        this.delegate = delegate;
        this.timeout = timeout;
        this.retry = Retry.of("ai-agent", RetryConfig.custom()
                .maxAttempts(Math.max(1, maxAttempts))
                .waitDuration(retryWait)
                .build());
    }

    @Override
    public List<DraftStep> draftSteps(String goalTitle, String categoryName) {
        Supplier<List<DraftStep>> call = () -> callWithTimeout(goalTitle, categoryName);
        try {
            return Retry.decorateSupplier(retry, call).get();
        } catch (RuntimeException e) {
            throw new AiUnavailableException("AI agent is unavailable", e);
        }
    }

    private List<DraftStep> callWithTimeout(String goalTitle, String categoryName) {
        Future<List<DraftStep>> future = executor.submit(() -> delegate.draftSteps(goalTitle, categoryName));
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new IllegalStateException("AI call timed out after " + timeout, e);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("AI call interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("AI call failed", e.getCause());
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
