package com.dayops.controller;

import com.dayops.model.User;
import com.dayops.model.Category;
import com.dayops.model.Step;
import com.dayops.model.Task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Request and response shapes of the REST API. Kept apart from module types so the API can evolve alone. */
final class ApiModels {

    private ApiModels() {
    }

    // ---- auth / users
    record RegisterRequest(@NotBlank @Size(max = 30) String username,
                           @NotBlank @Size(min = 8, max = 100) String password,
                           @NotBlank @Size(max = 60) String displayName) {
    }

    record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    record CreateChildRequest(@NotBlank @Size(max = 60) String displayName,
                              @NotBlank @Size(max = 30) String username,
                              @NotBlank @Size(max = 6) String pin) {
    }

    record UserDto(String id, String username, String displayName, String type, String guardianId) {
        static UserDto of(User user) {
            return new UserDto(user.id(), user.username(), user.displayName(), user.type().name(),
                    user.guardianId());
        }
    }

    record AuthResponse(String token, UserDto user) {
    }

    // ---- categories / tasks / steps
    record CategoryRequest(@NotBlank @Size(max = 60) String name) {
    }

    record CategoryDto(String id, String name) {
        static CategoryDto of(Category category) {
            return new CategoryDto(category.id(), category.name());
        }
    }

    record TaskRequest(@NotBlank String categoryId,
                       @NotBlank @Size(max = 120) String title,
                       @Size(max = 1000) String description,
                       LocalDate startDate,
                       LocalDate targetDate,
                       @Min(1) @Max(1440) Integer estimateMinutes) {
    }

    record StepRequest(@NotBlank @Size(max = 120) String title,
                       @Min(1) @Max(1440) Integer estimateMinutes) {
    }

    record AddStepsRequest(@NotEmpty @Valid List<StepRequest> steps) {
    }

    record ReorderRequest(@NotNull List<String> stepIds) {
    }

    record StepDto(String id, String title, Integer estimateMinutes, boolean done) {
        static StepDto of(Step step) {
            return new StepDto(step.id(), step.title(), step.estimateMinutes(), step.done());
        }
    }

    record TaskDto(String id, String categoryId, String title, String description, LocalDate startDate,
                   LocalDate targetDate, Integer estimateMinutes, String status, double progress,
                   List<StepDto> steps) {
        static TaskDto of(Task task) {
            return new TaskDto(task.id(), task.categoryId(), task.title(), task.description(), task.startDate(),
                    task.targetDate(), task.estimateMinutes(), task.status().name(), task.progress(),
                    task.steps().stream().map(StepDto::of).toList());
        }
    }

    // ---- AI drafts
    record DraftStepDto(@NotBlank @Size(max = 120) String title, @Min(1) @Max(1440) Integer estimateMinutes) {
    }

    record DraftsResponse(String source, List<DraftStepDto> drafts, String notice) {
    }

    record AcceptDraftsRequest(@NotEmpty @Valid List<DraftStepDto> steps) {
    }

    // ---- social
    record CircleRequest(@NotBlank @Size(max = 60) String name) {
    }

    record AddChildToCircleRequest(@NotBlank String username) {
    }

    record InviteRequest(@NotBlank String username, @NotBlank String role) {
    }

    record InvitationDto(String id, String circleId, String circleName, String inviterName, String role,
                         String status) {
        static InvitationDto of(com.dayops.model.Invitation i) {
            return new InvitationDto(i.id(), i.circleId(), i.circleName(), i.inviterName(), i.role().name(),
                    i.status().name());
        }
    }

    record MemberDto(String userId, String username, String displayName, String role) {
    }

    record CircleDto(String id, String name, List<MemberDto> members) {
    }

    record PrivacyRequest(@NotBlank String mode, Set<String> allowedUserIds, String appearance) {
    }

    record PrivacyDto(String taskId, String mode, Set<String> allowedUserIds, String appearance) {
    }
}
