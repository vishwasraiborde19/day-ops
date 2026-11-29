package com.learninghub.model.dto;

import com.learninghub.model.TopicDetail;

import java.time.LocalDate;

public record DetailView(TopicDetail.RefType refType, String resourceTitle, String url, String note, LocalDate remindOn) {
    public static final DetailView EMPTY = new DetailView(null, null, null, null, null);

    public static DetailView of(TopicDetail d) {
        return new DetailView(d.getRefType(), d.getResourceTitle(), d.getUrl(), d.getNote(), d.getRemindOn());
    }
}
