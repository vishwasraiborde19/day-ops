package com.learninghub.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

/** What the centre and right panes of the learning screen show for one topic: resource, note and reminder. */
@Entity
@Table(name = "topic_detail")
public class TopicDetail {
    public enum RefType { VIDEO, BOOK, ARTICLE, LINK }

    @Id
    private UUID topicId;
    @Enumerated(EnumType.STRING)
    private RefType refType;
    private String resourceTitle;
    @Column(length = 2000)
    private String url;
    @Column(length = 10000)
    private String note;
    private LocalDate remindOn;

    protected TopicDetail() {
    }

    public TopicDetail(UUID topicId) {
        this.topicId = topicId;
    }

    public void replace(RefType refType, String resourceTitle, String url, String note, LocalDate remindOn) {
        this.refType = refType;
        this.resourceTitle = resourceTitle;
        this.url = url;
        this.note = note;
        this.remindOn = remindOn;
    }

    public RefType getRefType() { return refType; }
    public String getResourceTitle() { return resourceTitle; }
    public String getUrl() { return url; }
    public String getNote() { return note; }
    public LocalDate getRemindOn() { return remindOn; }
}
