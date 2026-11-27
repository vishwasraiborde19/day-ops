package com.dayops.app.web;

import com.dayops.runtimeplanner.RuntimePlannerService;
import com.dayops.model.TodayItem;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/today")
class TodayController {

    private final RuntimePlannerService planner;

    TodayController(RuntimePlannerService planner) {
        this.planner = planner;
    }

    @GetMapping
    List<TodayItem> today(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Integer minutes) {
        return planner.today(jwt.getSubject(), minutes);
    }
}
