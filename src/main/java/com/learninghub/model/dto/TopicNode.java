package com.learninghub.model.dto;

import com.learninghub.model.Topic;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A topic and its sub-topics, as the web UI draws the tree. {@code position} is the 0-based index among its
 * siblings; the UI shows it 1-based ("2", "2.1") and uses it to reorder. {@code confidence} is the learner's own
 * red / amber / green rating, null until they rate it.
 */
public record TopicNode(UUID id, String title, int position, Topic.Status status, Topic.Confidence confidence,
                        LocalDate completedOn, List<TopicNode> children) {
    public static TopicNode of(Topic t, List<TopicNode> children) {
        return new TopicNode(t.getId(), t.getTitle(), t.getPosition(), t.getStatus(), t.getConfidence(),
                t.getCompletedOn(), children);
    }
}
