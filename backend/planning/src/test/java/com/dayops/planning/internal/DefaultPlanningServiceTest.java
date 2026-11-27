package com.dayops.planning.internal;

import com.dayops.model.Step;
import com.dayops.kernel.ConflictException;
import com.dayops.kernel.NotFoundException;
import com.dayops.model.Category;
import com.dayops.planning.CategoryRepository;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import com.dayops.model.TaskDetails;
import com.dayops.planning.TaskRepository;
import com.dayops.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class DefaultPlanningServiceTest {

    private final Map<String, Category> categoryStore = new HashMap<>();
    private final Map<String, Task> taskStore = new HashMap<>();
    private ApplicationEventPublisher events;
    private DefaultPlanningService planning;
    private Category learning;

    @BeforeEach
    void setUp() {
        CategoryRepository categories = new CategoryRepository() {
            public Category save(Category c) {
                categoryStore.put(c.id(), c.copy());
                return c.copy();
            }

            public Optional<Category> findById(String id) {
                return Optional.ofNullable(categoryStore.get(id)).map(Category::copy);
            }

            public List<Category> findByOwner(String ownerId) {
                return categoryStore.values().stream().filter(c -> c.ownerId().equals(ownerId))
                        .map(Category::copy).toList();
            }

            public void delete(String id) {
                categoryStore.remove(id);
            }
        };
        TaskRepository tasks = new TaskRepository() {
            public Task save(Task t) {
                taskStore.put(t.id(), t.copy());
                return t.copy();
            }

            public Optional<Task> findById(String id) {
                return Optional.ofNullable(taskStore.get(id)).map(Task::copy);
            }

            public List<Task> findByOwner(String ownerId) {
                return taskStore.values().stream().filter(t -> t.ownerId().equals(ownerId)).map(Task::copy).toList();
            }

            public void delete(String id) {
                taskStore.remove(id);
            }
        };
        events = mock(ApplicationEventPublisher.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-10T10:00:00Z"), ZoneOffset.UTC);
        planning = new DefaultPlanningService(categories, tasks, events, clock);
        learning = planning.createCategory("u1", "Learning");
    }

    private Task newTask(String title, int steps) {
        Task task = planning.createTask("u1", new TaskDetails(learning.id(), title, null, null, null, null));
        if (steps > 0) {
            task = planning.addSteps("u1", task.id(), java.util.stream.IntStream.range(0, steps)
                    .mapToObj(i -> new StepInput("Step " + i, 10)).toList());
        }
        return task;
    }

    @Test
    void newTaskStartsTodayAndNotStarted() {
        Task task = newTask("Python", 0);
        assertThat(task.status()).isEqualTo(TaskStatus.NOT_STARTED);
        assertThat(task.startDate()).isEqualTo(LocalDate.of(2026, 6, 10));
        assertThat(task.progress()).isZero();
    }

    @Test
    void completingAStepUpdatesProgress() {
        Task task = newTask("Python", 4);
        Task after = planning.completeStep("u1", task.id(), task.steps().get(0).id());

        assertThat(after.progress()).isEqualTo(0.25);
        assertThat(after.status()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void completingTheSameStepTwiceIsHarmless() {
        Task task = newTask("Python", 2);
        String stepId = task.steps().get(0).id();
        planning.completeStep("u1", task.id(), stepId);
        Task again = planning.completeStep("u1", task.id(), stepId);
        assertThat(again.progress()).isEqualTo(0.5);
    }

    @Test
    void completingTheLastStepCompletesTheTask() {
        Task task = newTask("Python", 2);
        planning.completeStep("u1", task.id(), task.steps().get(0).id());
        Task done = planning.completeStep("u1", task.id(), task.steps().get(1).id());

        assertThat(done.status()).isEqualTo(TaskStatus.DONE);
        assertThat(done.progress()).isEqualTo(1.0);
    }

    @Test
    void addingStepsToAFinishedTaskReopensIt() {
        Task task = newTask("Python", 1);
        planning.completeStep("u1", task.id(), task.steps().get(0).id());
        Task reopened = planning.addSteps("u1", task.id(), List.of(new StepInput("One more", 5)));
        assertThat(reopened.status()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void reorderingRequiresEveryStepExactlyOnce() {
        Task task = newTask("Python", 3);
        List<String> ids = task.steps().stream().map(s -> s.id()).toList();
        assertThatThrownBy(() -> planning.reorderSteps("u1", task.id(), ids.subList(0, 2)))
                .hasMessageContaining("every step");

        Task reordered = planning.reorderSteps("u1", task.id(), List.of(ids.get(2), ids.get(0), ids.get(1)));
        assertThat(reordered.steps().get(0).id()).isEqualTo(ids.get(2));
    }

    @Test
    void otherPeoplesTasksLookLikeTheyDoNotExist() {
        Task task = newTask("Python", 0);
        assertThatThrownBy(() -> planning.getTask("intruder", task.id())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> planning.completeTask("intruder", task.id())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> planning.deleteTask("intruder", task.id())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void categoryNamesAreUniquePerOwnerIgnoringCase() {
        assertThatThrownBy(() -> planning.createCategory("u1", "learning")).isInstanceOf(ConflictException.class);
        planning.createCategory("u2", "Learning"); // a different owner may reuse the name
    }

    @Test
    void aCategoryWithTasksNeedsConfirmationToDelete() {
        newTask("Python", 0);
        assertThatThrownBy(() -> planning.deleteCategory("u1", learning.id(), false))
                .isInstanceOf(ConflictException.class);

        planning.deleteCategory("u1", learning.id(), true);
        assertThat(planning.findTasks("u1", null, null)).isEmpty();
        assertThat(planning.categoriesOf("u1")).isEmpty();
    }

    @Test
    void targetDateCannotBeBeforeStartDate() {
        assertThatThrownBy(() -> planning.createTask("u1", new TaskDetails(learning.id(), "Bad",
                null, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 1), null)))
                .hasMessageContaining("before the start");
    }

    @Test
    void validationRejectsBlankTitles() {
        assertThatThrownBy(() -> planning.createTask("u1",
                new TaskDetails(learning.id(), "  ", null, null, null, null))).hasMessageContaining("Title");
    }
}
