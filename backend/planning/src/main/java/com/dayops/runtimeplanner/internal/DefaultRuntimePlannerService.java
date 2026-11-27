package com.dayops.runtimeplanner.internal;

import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.Step;
import com.dayops.model.Task;
import com.dayops.model.TaskStatus;
import com.dayops.runtimeplanner.RuntimePlannerService;
import com.dayops.model.TodayItem;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MVP planner: takes the next open step of each open task, most urgent first, and picks
 * round-robin across categories so one category cannot crowd out the others.
 */
@Service
class DefaultRuntimePlannerService implements RuntimePlannerService {

    private final PlanningService planning;
    private final int maxSteps;
    private final int defaultStepMinutes;

    DefaultRuntimePlannerService(PlanningService planning,
                                 @Value("${dayops.planner.max-steps:3}") int maxSteps,
                                 @Value("${dayops.planner.default-step-minutes:15}") int defaultStepMinutes) {
        this.planning = planning;
        this.maxSteps = maxSteps;
        this.defaultStepMinutes = defaultStepMinutes;
    }

    @Override
    public List<TodayItem> today(String userId, Integer availableMinutes) {
        Map<String, String> categoryNames = planning.categoriesOf(userId).stream()
                .collect(Collectors.toMap(Category::id, Category::name));

        // Candidate = next open step of each open task, grouped by category, most urgent task first.
        Comparator<Task> urgency = Comparator
                .comparing((Task task) -> task.targetDate() == null ? LocalDate.MAX : task.targetDate())
                .thenComparing(Task::createdAt);
        Map<String, List<TodayItem>> byCategory = new LinkedHashMap<>();
        planning.findTasks(userId, null, null).stream()
                .filter(task -> task.status() != TaskStatus.DONE)
                .sorted(urgency)
                .forEach(task -> task.steps().stream().filter(step -> !step.done()).findFirst()
                        .ifPresent(step -> byCategory
                                .computeIfAbsent(task.categoryId(), id -> new ArrayList<>())
                                .add(toItem(task, step, categoryNames))));

        List<TodayItem> picked = new ArrayList<>();
        int remaining = availableMinutes == null ? Integer.MAX_VALUE : availableMinutes;
        boolean tookAny = true;
        while (picked.size() < maxSteps && tookAny) {
            tookAny = false;
            for (List<TodayItem> queue : byCategory.values()) {
                if (picked.size() >= maxSteps) {
                    break;
                }
                while (!queue.isEmpty()) {
                    TodayItem candidate = queue.remove(0);
                    int minutes = candidate.estimateMinutes() == null ? defaultStepMinutes
                            : candidate.estimateMinutes();
                    if (minutes <= remaining) {
                        picked.add(candidate);
                        remaining -= minutes;
                        tookAny = true;
                        break;
                    }
                }
            }
        }
        return picked;
    }

    private TodayItem toItem(Task task, Step step, Map<String, String> categoryNames) {
        return new TodayItem(task.id(), task.title(), task.categoryId(),
                categoryNames.getOrDefault(task.categoryId(), ""), step.id(), step.title(),
                step.estimateMinutes());
    }
}
