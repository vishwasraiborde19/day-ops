package com.dayops.runtimeplanner.internal;

import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.Step;
import com.dayops.model.Task;
import com.dayops.model.TodayItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultRuntimePlannerServiceTest {

    private PlanningService planning;
    private final List<Task> tasks = new ArrayList<>();
    private DefaultRuntimePlannerService planner;

    @BeforeEach
    void setUp() {
        planning = mock(PlanningService.class);
        when(planning.categoriesOf("u1")).thenReturn(List.of(
                new Category("learn", "u1", "Learning", Instant.now()),
                new Category("health", "u1", "Health", Instant.now()),
                new Category("money", "u1", "Money", Instant.now())));
        when(planning.findTasks("u1", null, null)).thenReturn(tasks);
        planner = new DefaultRuntimePlannerService(planning, 3, 15);
    }

    private Task task(String id, String categoryId, LocalDate target, Integer... stepMinutes) {
        Task task = new Task(id, "u1", categoryId, "Goal " + id, null, target, null, LocalDate.now(), Instant.now());
        for (int i = 0; i < stepMinutes.length; i++) {
            task.steps().add(new Step(id + "-s" + i, "Step " + i + " of " + id, stepMinutes[i]));
        }
        tasks.add(task);
        return task;
    }

    @Test
    void picksOneStepPerCategoryBeforeTakingASecondFromTheSame() {
        task("t1", "learn", null, 10, 10, 10);
        task("t2", "health", null, 10, 10);
        task("t3", "money", null, 10);

        List<TodayItem> today = planner.today("u1", null);

        assertThat(today).extracting(TodayItem::categoryId).containsExactlyInAnyOrder("learn", "health", "money");
    }

    @Test
    void neverReturnsMoreThanTheConfiguredLimit() {
        task("t1", "learn", null, 10);
        task("t2", "health", null, 10);
        task("t3", "money", null, 10);
        task("t4", "learn", null, 10);

        assertThat(planner.today("u1", null)).hasSize(3);
    }

    @Test
    void mostUrgentGoalComesFirstWithinACategory() {
        task("later", "learn", LocalDate.now().plusDays(30), 10);
        task("soon", "learn", LocalDate.now().plusDays(2), 10);

        assertThat(planner.today("u1", null).get(0).taskId()).isEqualTo("soon");
    }

    @Test
    void respectsTheTimeBudget() {
        task("t1", "learn", null, 40);
        task("t2", "health", null, 30);
        task("t3", "money", null, 20);

        List<TodayItem> today = planner.today("u1", 50);

        int total = today.stream().mapToInt(i -> i.estimateMinutes() == null ? 15 : i.estimateMinutes()).sum();
        assertThat(total).isLessThanOrEqualTo(50);
        assertThat(today).isNotEmpty();
    }

    @Test
    void skipsFinishedStepsAndFinishedTasks() {
        Task partly = task("t1", "learn", null, 10, 10);
        partly.steps().get(0).markDone(Instant.now());
        Task finished = task("t2", "health", null, 10);
        finished.markDone(Instant.now());

        List<TodayItem> today = planner.today("u1", null);

        assertThat(today).extracting(TodayItem::stepId).containsExactly("t1-s1");
    }

    @Test
    void emptyWhenThereIsNothingToDo() {
        assertThat(planner.today("u1", null)).isEmpty();
    }
}
