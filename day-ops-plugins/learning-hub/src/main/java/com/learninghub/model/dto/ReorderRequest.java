package com.learninghub.model.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

/** The new order of the topics at one level: {@code parentId} is null for top-level topics, else the parent's id. */
public record ReorderRequest(UUID parentId, @NotEmpty List<UUID> ids) {
}
