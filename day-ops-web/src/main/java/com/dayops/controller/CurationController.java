package com.dayops.controller;

import com.dayops.model.DraftStep;
import com.dayops.controller.ApiModels.AcceptDraftsRequest;
import com.dayops.controller.ApiModels.DraftStepDto;
import com.dayops.controller.ApiModels.DraftsResponse;
import com.dayops.controller.ApiModels.TaskDto;
import com.dayops.service.PlanCurationService;
import com.dayops.model.StepDrafts;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tasks/{taskId}/step-drafts")
class CurationController {

    private final PlanCurationService curation;

    CurationController(PlanCurationService curation) {
        this.curation = curation;
    }

    /** Asks for suggestions. Saves nothing. */
    @PostMapping
    DraftsResponse draft(@AuthenticationPrincipal Jwt jwt, @PathVariable String taskId) {
        StepDrafts drafts = curation.draftSteps(jwt.getSubject(), taskId);
        return new DraftsResponse(drafts.source().name(),
                drafts.drafts().stream().map(d -> new DraftStepDto(d.title(), d.estimateMinutes())).toList(),
                drafts.notice());
    }

    /** Saves the steps the user chose (after any edits). */
    @PostMapping("/accept")
    @ResponseStatus(HttpStatus.CREATED)
    TaskDto accept(@AuthenticationPrincipal Jwt jwt, @PathVariable String taskId,
                   @Valid @RequestBody AcceptDraftsRequest request) {
        return TaskDto.of(curation.acceptDrafts(jwt.getSubject(), taskId,
                request.steps().stream().map(s -> new DraftStep(s.title(), s.estimateMinutes())).toList()));
    }
}
