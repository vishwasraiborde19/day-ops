package com.dayops.planning;

import com.dayops.model.Category;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import com.dayops.model.TaskDetails;
import com.dayops.model.TaskStatus;
import java.util.List;

/**
 * Public API of the planning module. Methods taking an {@code ownerId} enforce ownership;
 * the {@code ...OwnedBy} readers do not, and exist for modules that apply their own visibility rules.
 */
public interface PlanningService {

    // --- categories ---
    Category createCategory(String ownerId, String name);

    List<Category> categoriesOf(String ownerId);

    Category renameCategory(String ownerId, String categoryId, String name);

    /** Fails with a conflict if the category has tasks and {@code deleteTasks} is false. */
    void deleteCategory(String ownerId, String categoryId, boolean deleteTasks);

    // --- tasks ---
    Task createTask(String ownerId, TaskDetails details);

    Task updateTask(String ownerId, String taskId, TaskDetails details);

    Task completeTask(String ownerId, String taskId);

    void deleteTask(String ownerId, String taskId);

    Task getTask(String ownerId, String taskId);

    /** Filters are optional (null = no filter). */
    List<Task> findTasks(String ownerId, String categoryId, TaskStatus status);

    // --- steps ---
    Task addSteps(String ownerId, String taskId, List<StepInput> steps);

    Task updateStep(String ownerId, String taskId, String stepId, StepInput input);

    Task removeStep(String ownerId, String taskId, String stepId);

    Task reorderSteps(String ownerId, String taskId, List<String> stepIdsInOrder);

    /** Completing an already completed step does nothing (safe to retry). */
    Task completeStep(String ownerId, String taskId, String stepId);

    // --- readers for modules that do their own visibility checks ---
    List<Task> tasksOwnedBy(String userId);

    List<Category> categoriesOwnedBy(String userId);
}
