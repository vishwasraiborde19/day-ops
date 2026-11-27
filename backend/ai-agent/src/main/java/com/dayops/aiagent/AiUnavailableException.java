package com.dayops.aiagent;

/** The AI provider failed or timed out. Callers are expected to fall back gracefully. */
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
