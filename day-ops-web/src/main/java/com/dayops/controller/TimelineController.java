package com.dayops.controller;

import com.dayops.model.Timeline;
import com.dayops.service.TimelineService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/timeline")
@ConditionalOnExpression("${dayops.timeline.enabled:true} and ${dayops.social.enabled:true}")
class TimelineController {

    private final TimelineService timeline;

    TimelineController(TimelineService timeline) {
        this.timeline = timeline;
    }

    @GetMapping
    Timeline timeline(@AuthenticationPrincipal Jwt jwt) {
        return timeline.timelineFor(jwt.getSubject());
    }
}
