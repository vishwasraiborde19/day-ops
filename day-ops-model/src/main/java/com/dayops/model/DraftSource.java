package com.dayops.model;

public enum DraftSource {
    /** Freshly produced by the AI agent. */
    AI,
    /** A plan the AI produced earlier for the same goal, served while the AI is down. */
    CACHE,
    /** A built-in generic template (AI off or unavailable and nothing cached). */
    TEMPLATE
}
