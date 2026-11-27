package com.dayops.kernel.events;

/** Published by planning when a task is deleted, so other modules can drop data about it. */
public record TaskDeleted(String userId, String taskId) {
}
