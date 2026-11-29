package com.learninghub.model.dto;

import com.learninghub.model.TopicDetail;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DetailRequest(
        TopicDetail.RefType refType,
        @Size(max = 200) String resourceTitle,
        @Size(max = 2000) @Pattern(regexp = "^$|https?://.+", message = "must start with http:// or https://") String url,
        @Size(max = 10000) String note,
        LocalDate remindOn) {
}
