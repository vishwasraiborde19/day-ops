package com.dayops.controller;

import com.dayops.controller.ApiModels.AddStepsRequest;
import com.dayops.controller.ApiModels.CategoryDto;
import com.dayops.controller.ApiModels.CategoryRequest;
import com.dayops.controller.ApiModels.ReorderRequest;
import com.dayops.controller.ApiModels.StepRequest;
import com.dayops.controller.ApiModels.TaskDto;
import com.dayops.controller.ApiModels.TaskRequest;
import com.dayops.service.PlanningService;
import com.dayops.model.StepInput;
import com.dayops.model.TaskDetails;
import com.dayops.model.TaskStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
class PlanningController {

    private final PlanningService planning;

    PlanningController(PlanningService planning) {
        this.planning = planning;
    }

    // ---- categories

    @GetMapping("/categories")
    List<CategoryDto> categories(@AuthenticationPrincipal Jwt jwt) {
        return planning.categoriesOf(jwt.getSubject()).stream().map(CategoryDto::of).toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    CategoryDto createCategory(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CategoryRequest request) {
        return CategoryDto.of(planning.createCategory(jwt.getSubject(), request.name()));
    }

    @PutMapping("/categories/{id}")
    CategoryDto renameCategory(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                               @Valid @RequestBody CategoryRequest request) {
        return CategoryDto.of(planning.renameCategory(jwt.getSubject(), id, request.name()));
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCategory(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                        @RequestParam(defaultValue = "false") boolean deleteTasks) {
        planning.deleteCategory(jwt.getSubject(), id, deleteTasks);
    }

    // ---- tasks

    @GetMapping("/tasks")
    List<TaskDto> tasks(@AuthenticationPrincipal Jwt jwt,
                        @RequestParam(required = false) String categoryId,
                        @RequestParam(required = false) TaskStatus status) {
        return planning.findTasks(jwt.getSubject(), categoryId, status).stream().map(TaskDto::of).toList();
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    TaskDto createTask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TaskRequest request) {
        return TaskDto.of(planning.createTask(jwt.getSubject(), details(request)));
    }

    @GetMapping("/tasks/{id}")
    TaskDto task(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return TaskDto.of(planning.getTask(jwt.getSubject(), id));
    }

    @PutMapping("/tasks/{id}")
    TaskDto updateTask(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                       @Valid @RequestBody TaskRequest request) {
        return TaskDto.of(planning.updateTask(jwt.getSubject(), id, details(request)));
    }

    @PostMapping("/tasks/{id}/complete")
    TaskDto completeTask(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return TaskDto.of(planning.completeTask(jwt.getSubject(), id));
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteTask(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        planning.deleteTask(jwt.getSubject(), id);
    }

    // ---- steps

    @PostMapping("/tasks/{id}/steps")
    @ResponseStatus(HttpStatus.CREATED)
    TaskDto addSteps(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                     @Valid @RequestBody AddStepsRequest request) {
        List<StepInput> inputs = request.steps().stream()
                .map(s -> new StepInput(s.title(), s.estimateMinutes())).toList();
        return TaskDto.of(planning.addSteps(jwt.getSubject(), id, inputs));
    }

    @PutMapping("/tasks/{id}/steps/{stepId}")
    TaskDto updateStep(@AuthenticationPrincipal Jwt jwt, @PathVariable String id, @PathVariable String stepId,
                       @Valid @RequestBody StepRequest request) {
        return TaskDto.of(planning.updateStep(jwt.getSubject(), id, stepId,
                new StepInput(request.title(), request.estimateMinutes())));
    }

    @DeleteMapping("/tasks/{id}/steps/{stepId}")
    TaskDto removeStep(@AuthenticationPrincipal Jwt jwt, @PathVariable String id, @PathVariable String stepId) {
        return TaskDto.of(planning.removeStep(jwt.getSubject(), id, stepId));
    }

    @PostMapping("/tasks/{id}/steps/reorder")
    TaskDto reorder(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                    @Valid @RequestBody ReorderRequest request) {
        return TaskDto.of(planning.reorderSteps(jwt.getSubject(), id, request.stepIds()));
    }

    @PostMapping("/tasks/{id}/steps/{stepId}/complete")
    TaskDto completeStep(@AuthenticationPrincipal Jwt jwt, @PathVariable String id, @PathVariable String stepId) {
        return TaskDto.of(planning.completeStep(jwt.getSubject(), id, stepId));
    }

    private TaskDetails details(TaskRequest request) {
        return new TaskDetails(request.categoryId(), request.title(), request.description(),
                request.startDate(), request.targetDate(), request.estimateMinutes());
    }
}
