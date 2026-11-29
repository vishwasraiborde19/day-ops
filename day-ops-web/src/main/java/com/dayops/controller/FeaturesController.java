package com.dayops.controller;

import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lets the UI hide features that are switched off. Public so the login page can adapt too.
 * Each feature is switched with {@code dayops.<feature>.enabled} (on unless set to false); the module that
 * owns the feature reads the same property.
 */
@RestController
@RequestMapping("/api/v1/features")
class FeaturesController {

    private static final List<String> FEATURES = List.of("ai", "social", "timeline");

    private final Environment environment;

    FeaturesController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping
    Map<String, Boolean> features() {
        Map<String, Boolean> result = new LinkedHashMap<>();
        FEATURES.forEach(feature -> result.put(feature, isEnabled(feature)));
        return result;
    }

    private boolean isEnabled(String feature) {
        boolean own = environment.getProperty("dayops." + feature + ".enabled", Boolean.class, true);
        // The timeline reads other people's goals through social, so it cannot run without it.
        return "timeline".equals(feature) ? own && isEnabled("social") : own;
    }
}
