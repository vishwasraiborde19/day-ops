package com.dayops.model;


import java.util.List;

/** All visible goals of one member. {@code role} is null for the viewer's own lane. */
public record TimelineLane(String userId, String displayName, CircleRole role, boolean self,
                           List<TimelineGoal> goals) {
}
