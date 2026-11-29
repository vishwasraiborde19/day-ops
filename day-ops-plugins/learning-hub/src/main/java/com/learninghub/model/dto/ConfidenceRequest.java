package com.learninghub.model.dto;

import com.learninghub.model.Topic;

/** RED, AMBER or GREEN to rate a topic; null clears the rating. */
public record ConfidenceRequest(Topic.Confidence confidence) {
}
