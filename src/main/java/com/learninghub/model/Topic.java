package com.learninghub.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "topic", indexes = @Index(columnList = "userId"))
public class Topic {
    public enum Status { TODO, DONE }

    /** The learner's own rating of how well they know the topic (red = needs revising). Null = not rated yet. */
    public enum Confidence { RED, AMBER, GREEN }

    @Id
    private UUID id = UUID.randomUUID();
    @Column(nullable = false)
    private UUID userId;
    private UUID parentId;
    @Column(nullable = false)
    private String title;
    private int position;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.TODO;
    private LocalDate completedOn;
    @Enumerated(EnumType.STRING)
    private Confidence confidence;

    protected Topic() {
    }

    public Topic(UUID userId, UUID parentId, String title, int position) {
        this.userId = userId;
        this.parentId = parentId;
        this.title = title;
        this.position = position;
    }

    public void complete(LocalDate on) {
        this.status = Status.DONE;
        this.completedOn = on;
    }

    public void moveTo(int position) {
        this.position = position;
    }

    public void rate(Confidence confidence) {
        this.confidence = confidence;
    }

    public UUID getId() { return id; }
    public UUID getParentId() { return parentId; }
    public String getTitle() { return title; }
    public int getPosition() { return position; }
    public Status getStatus() { return status; }
    public LocalDate getCompletedOn() { return completedOn; }
    public Confidence getConfidence() { return confidence; }
}
