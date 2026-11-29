package com.learninghub.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AddTopicRequest(UUID parentId, @NotBlank @Size(max = 200) String title) {
}
