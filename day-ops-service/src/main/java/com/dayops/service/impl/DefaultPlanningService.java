package com.dayops.service.impl;

import com.dayops.model.exception.BadRequestException;
import com.dayops.model.exception.ConflictException;
import com.dayops.model.Ids;
import com.dayops.model.exception.NotFoundException;
import com.dayops.model.event.TaskDeleted;
import com.dayops.model.Category;
import com.dayops.dao.CategoryRepository;
import com.dayops.service.PlanningService;
import com.dayops.model.Step;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import com.dayops.model.TaskDetails;
import com.dayops.dao.TaskRepository;
import com.dayops.model.TaskStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
class DefaultPlanningService implements PlanningService {

    private static final int MAX_TITLE = 120;
    private static final int MAX_DESCRIPTION = 1000;
    private static final int MAX_ESTIMATE_MINUTES = 24 * 60;

    private final CategoryRepository categories;
    private final TaskRepository tasks;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    DefaultPlanningService(CategoryRepository categories, TaskRepository tasks,
                           ApplicationEventPublisher events, Clock clock) {
        this.categories = categories;
        this.tasks = tasks;
        this.events = events;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- categories

    @Override
    public Category createCategory(String ownerId, String name) {
        String clean = requireText(name, "Category name", 60);
        ensureCategoryNameFree(ownerId, clean, null);
        return categories.save(new Category(Ids.newId(), ownerId, clean, Instant.now(clock)));
    }

    @Override
    public List<Category> categoriesOf(String ownerId) {
        return sortedCategories(ownerId);
    }

    @Override
    public Category renameCategory(String ownerId, String categoryId, String name) {
        Category category = ownedCategory(ownerId, categoryId);
        String clean = requireText(name, "Category name", 60);
        ensureCategoryNameFree(ownerId, clean, categoryId);
        category.rename(clean);
        return categories.save(category);
    }

    @Override
    public void deleteCategory(String ownerId, String categoryId, boolean deleteTasks) {
        ownedCategory(ownerId, categoryId);
        List<Task> inCategory = tasks.findByOwner(ownerId).stream()
                .filter(task -> task.categoryId().equals(categoryId)).toList();
        if (!inCategory.isEmpty() && !deleteTasks) {
            throw new ConflictException("Category still has " + inCategory.size()
                    + " task(s). Move them or confirm deleting them.");
        }
        inCategory.forEach(task -> deleteTask(ownerId, task.id()));
        categories.delete(categoryId);
    }

    // ---------------------------------------------------------------- tasks

    @Override
    public Task createTask(String ownerId, TaskDetails details) {
        validateDetails(ownerId, details);
        Instant now = Instant.now(clock);
        Task task = new Task(Ids.newId(), ownerId, details.categoryId(), details.title().trim(),
                blankToNull(details.description()), details.targetDate(), details.estimateMinutes(),
                details.startDate() != null ? details.startDate() : LocalDate.now(clock), now);
        return tasks.save(task);
    }

    @Override
    public Task updateTask(String ownerId, String taskId, TaskDetails details) {
        Task task = ownedTask(ownerId, taskId);
        validateDetails(ownerId, details);
        LocalDate start = details.startDate() != null ? details.startDate() : task.startDate();
        if (details.targetDate() != null && details.targetDate().isBefore(start)) {
            throw new BadRequestException("Target date cannot be before the start date");
        }
        task.update(details.categoryId(), details.title().trim(), blankToNull(details.description()),
                details.startDate(), details.targetDate(), details.estimateMinutes());
        return tasks.save(task);
    }

    @Override
    public Task completeTask(String ownerId, String taskId) {
        Task task = ownedTask(ownerId, taskId);
        if (task.status() == TaskStatus.DONE) {
            return task;
        }
        Instant now = Instant.now(clock);
        task.markDone(now);
        return tasks.save(task);
    }

    @Override
    public void deleteTask(String ownerId, String taskId) {
        ownedTask(ownerId, taskId);
        tasks.delete(taskId);
        events.publishEvent(new TaskDeleted(ownerId, taskId));
    }

    @Override
    public Task getTask(String ownerId, String taskId) {
        return ownedTask(ownerId, taskId);
    }

    @Override
    public List<Task> findTasks(String ownerId, String categoryId, TaskStatus status) {
        return tasks.findByOwner(ownerId).stream()
                .filter(task -> categoryId == null || task.categoryId().equals(categoryId))
                .filter(task -> status == null || task.status() == status)
                .sorted(Comparator.comparing(Task::createdAt))
                .toList();
    }

    // ---------------------------------------------------------------- steps

    @Override
    public Task addSteps(String ownerId, String taskId, List<StepInput> inputs) {
        Task task = ownedTask(ownerId, taskId);
        if (inputs == null || inputs.isEmpty()) {
            throw new BadRequestException("At least one step is required");
        }
        List<Step> created = new ArrayList<>();
        for (StepInput input : inputs) {
            created.add(new Step(Ids.newId(), requireText(input.title(), "Step title", MAX_TITLE),
                    validEstimate(input.estimateMinutes())));
        }
        task.steps().addAll(created);
        if (task.status() == TaskStatus.DONE) {
            task.reopen();
        } else {
            task.refreshStatus();
        }
        return tasks.save(task);
    }

    @Override
    public Task updateStep(String ownerId, String taskId, String stepId, StepInput input) {
        Task task = ownedTask(ownerId, taskId);
        Step step = findStep(task, stepId);
        step.edit(requireText(input.title(), "Step title", MAX_TITLE), validEstimate(input.estimateMinutes()));
        return tasks.save(task);
    }

    @Override
    public Task removeStep(String ownerId, String taskId, String stepId) {
        Task task = ownedTask(ownerId, taskId);
        Step step = findStep(task, stepId);
        task.steps().remove(step);
        task.refreshStatus();
        return tasks.save(task);
    }

    @Override
    public Task reorderSteps(String ownerId, String taskId, List<String> stepIdsInOrder) {
        Task task = ownedTask(ownerId, taskId);
        Set<String> existing = new HashSet<>();
        task.steps().forEach(step -> existing.add(step.id()));
        if (stepIdsInOrder == null || stepIdsInOrder.size() != existing.size()
                || !existing.equals(new HashSet<>(stepIdsInOrder))) {
            throw new BadRequestException("Reorder must list every step of the task exactly once");
        }
        List<Step> reordered = new ArrayList<>();
        for (String id : stepIdsInOrder) {
            reordered.add(findStep(task, id));
        }
        task.steps().clear();
        task.steps().addAll(reordered);
        return tasks.save(task);
    }

    @Override
    public Task completeStep(String ownerId, String taskId, String stepId) {
        Task task = ownedTask(ownerId, taskId);
        Step step = findStep(task, stepId);
        if (step.done()) {
            return task;
        }
        Instant now = Instant.now(clock);
        step.markDone(now);
        task.refreshStatus();
        boolean allDone = task.steps().stream().allMatch(Step::done);
        boolean finishesTask = allDone && task.status() != TaskStatus.DONE;
        if (finishesTask) {
            task.markDone(now);
        }
        return tasks.save(task);
    }

    // ---------------------------------------------------------------- readers

    @Override
    public List<Task> tasksOwnedBy(String userId) {
        return tasks.findByOwner(userId);
    }

    @Override
    public List<Category> categoriesOwnedBy(String userId) {
        return categories.findByOwner(userId);
    }

    // ---------------------------------------------------------------- helpers

    private Task ownedTask(String ownerId, String taskId) {
        // Not found and not yours look the same, so ids of other people's tasks cannot be probed.
        return tasks.findById(taskId).filter(task -> task.ownerId().equals(ownerId))
                .orElseThrow(() -> new NotFoundException("Task not found"));
    }

    private Category ownedCategory(String ownerId, String categoryId) {
        return categories.findById(categoryId).filter(category -> category.ownerId().equals(ownerId))
                .orElseThrow(() -> new NotFoundException("Category not found"));
    }

    private Step findStep(Task task, String stepId) {
        return task.steps().stream().filter(step -> step.id().equals(stepId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Step not found"));
    }

    private List<Category> sortedCategories(String ownerId) {
        return categories.findByOwner(ownerId).stream()
                .sorted(Comparator.comparing(Category::createdAt)).toList();
    }

    private void ensureCategoryNameFree(String ownerId, String name, String exceptId) {
        boolean taken = categories.findByOwner(ownerId).stream()
                .anyMatch(c -> c.name().equalsIgnoreCase(name) && !c.id().equals(exceptId));
        if (taken) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
    }

    private void validateDetails(String ownerId, TaskDetails details) {
        if (details == null) {
            throw new BadRequestException("Task details are required");
        }
        requireText(details.title(), "Title", MAX_TITLE);
        if (details.description() != null && details.description().length() > MAX_DESCRIPTION) {
            throw new BadRequestException("Description is too long");
        }
        if (details.categoryId() == null) {
            throw new BadRequestException("A category is required");
        }
        ownedCategory(ownerId, details.categoryId());
        validEstimate(details.estimateMinutes());
        if (details.startDate() != null && details.targetDate() != null
                && details.targetDate().isBefore(details.startDate())) {
            throw new BadRequestException("Target date cannot be before the start date");
        }
    }

    private Integer validEstimate(Integer minutes) {
        if (minutes != null && (minutes < 1 || minutes > MAX_ESTIMATE_MINUTES)) {
            throw new BadRequestException("Estimate must be between 1 and " + MAX_ESTIMATE_MINUTES + " minutes");
        }
        return minutes;
    }

    private String requireText(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
        String clean = value.trim();
        if (clean.length() > max) {
            throw new BadRequestException(field + " must be at most " + max + " characters");
        }
        return clean;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
