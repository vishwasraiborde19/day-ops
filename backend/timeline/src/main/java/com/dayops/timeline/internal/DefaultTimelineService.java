package com.dayops.timeline.internal;

import com.dayops.identity.IdentityService;
import com.dayops.model.User;
import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.Task;
import com.dayops.model.CircleRole;
import com.dayops.model.Peer;
import com.dayops.social.SocialService;
import com.dayops.model.Visibility;
import com.dayops.model.GoalStatus;
import com.dayops.timeline.StatusRule;
import com.dayops.model.Timeline;
import com.dayops.model.TimelineGoal;
import com.dayops.model.TimelineLane;
import com.dayops.timeline.TimelineService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@ConditionalOnExpression("${dayops.timeline.enabled:true} and ${dayops.social.enabled:true}")
class DefaultTimelineService implements TimelineService {

    private static final String PRIVATE_TITLE = "Private goal";

    private final PlanningService planning;
    private final SocialService social;
    private final IdentityService identity;
    private final Clock clock;
    private final StatusRule rule;

    DefaultTimelineService(PlanningService planning, SocialService social, IdentityService identity, Clock clock,
                           @Value("${dayops.timeline.on-track-tolerance:0.10}") double onTrackTolerance,
                           @Value("${dayops.timeline.at-risk-tolerance:0.30}") double atRiskTolerance) {
        this.planning = planning;
        this.social = social;
        this.identity = identity;
        this.clock = clock;
        this.rule = new StatusRule(onTrackTolerance, atRiskTolerance);
    }

    @Override
    public Timeline timelineFor(String viewerId) {
        LocalDate today = LocalDate.now(clock);
        List<TimelineLane> lanes = new ArrayList<>();
        lanes.add(lane(viewerId, viewerId, null, true, today));
        for (Peer peer : social.peersOf(viewerId)) {
            TimelineLane lane = lane(viewerId, peer.userId(), peer.role(), false, today);
            if (lane != null) {
                lanes.add(lane);
            }
        }
        List<TimelineGoal> all = lanes.stream().flatMap(l -> l.goals().stream()).toList();
        LocalDate from = all.stream().map(TimelineGoal::startDate).min(Comparator.naturalOrder())
                .map(d -> d.isBefore(today.minusDays(14)) ? d : today.minusDays(14)).orElse(today.minusDays(14));
        LocalDate to = all.stream().map(TimelineGoal::targetDate).filter(d -> d != null)
                .max(Comparator.naturalOrder())
                .map(d -> d.isAfter(today.plusDays(30)) ? d : today.plusDays(30)).orElse(today.plusDays(30));
        return new Timeline(today, from, to, lanes);
    }

    private TimelineLane lane(String viewerId, String memberId, CircleRole role, boolean self, LocalDate today) {
        User member = identity.findById(memberId).orElse(null);
        if (member == null) {
            return null;
        }
        Map<String, String> categoryNames = planning.categoriesOwnedBy(memberId).stream()
                .collect(Collectors.toMap(Category::id, Category::name));
        List<TimelineGoal> goals = new ArrayList<>();
        for (Task task : planning.tasksOwnedBy(memberId)) {
            Visibility visibility = social.visibility(viewerId, memberId, task.id());
            if (visibility == Visibility.HIDDEN) {
                continue;
            }
            goals.add(toGoal(task, visibility, categoryNames, today));
        }
        goals.sort(Comparator.comparing(TimelineGoal::startDate));
        return new TimelineLane(memberId, member.displayName(), role, self, goals);
    }

    private TimelineGoal toGoal(Task task, Visibility visibility, Map<String, String> categoryNames,
                                LocalDate today) {
        GoalStatus status = rule.statusOf(task, today);
        boolean full = visibility == Visibility.FULL;
        List<TimelineGoal.TimelineStep> steps = full
                ? task.steps().stream()
                .map(s -> new TimelineGoal.TimelineStep(s.id(), s.title(), s.done())).toList()
                : List.of();
        return new TimelineGoal(
                task.id(),
                full ? task.title() : PRIVATE_TITLE,
                full ? categoryNames.getOrDefault(task.categoryId(), "") : null,
                task.startDate(),
                task.targetDate(),
                rule.plannedProgress(task, today),
                task.progress(),
                status,
                status.label(),
                visibility,
                steps);
    }
}
