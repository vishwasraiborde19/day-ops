package com.dayops.app.web;

import com.dayops.app.web.ApiModels.AddChildToCircleRequest;
import com.dayops.app.web.ApiModels.InvitationDto;
import com.dayops.app.web.ApiModels.InviteRequest;
import com.dayops.app.web.ApiModels.CircleDto;
import com.dayops.app.web.ApiModels.CircleRequest;
import com.dayops.app.web.ApiModels.MemberDto;
import com.dayops.app.web.ApiModels.PrivacyDto;
import com.dayops.app.web.ApiModels.PrivacyRequest;
import com.dayops.identity.IdentityService;
import com.dayops.kernel.NotFoundException;
import com.dayops.planning.PlanningService;
import com.dayops.model.Circle;
import com.dayops.model.CircleRole;
import com.dayops.model.GoalPrivacy;
import com.dayops.model.PrivateAppearance;
import com.dayops.model.ShareMode;
import com.dayops.social.SocialService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@ConditionalOnProperty(prefix = "dayops.social", name = "enabled", havingValue = "true", matchIfMissing = true)
class SocialController {

    private final SocialService social;
    private final IdentityService identity;
    private final PlanningService planning;

    SocialController(SocialService social, IdentityService identity, PlanningService planning) {
        this.social = social;
        this.identity = identity;
        this.planning = planning;
    }

    @GetMapping("/circles")
    List<CircleDto> circles(@AuthenticationPrincipal Jwt jwt) {
        return social.circlesOf(jwt.getSubject()).stream().map(this::toDto).toList();
    }

    @PostMapping("/circles")
    @ResponseStatus(HttpStatus.CREATED)
    CircleDto createCircle(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CircleRequest request) {
        return toDto(social.createCircle(jwt.getSubject(), request.name()));
    }

    /** A parent adds their own child profile. Adults are invited instead. */
    @PostMapping("/circles/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    CircleDto addChild(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                       @Valid @RequestBody AddChildToCircleRequest request) {
        return toDto(social.addChild(jwt.getSubject(), id, request.username()));
    }

    @PostMapping("/circles/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    InvitationDto invite(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                         @Valid @RequestBody InviteRequest request) {
        return InvitationDto.of(social.invite(jwt.getSubject(), id, request.username(), Enums.parse(CircleRole.class, request.role())));
    }

    @GetMapping("/invitations")
    List<InvitationDto> invitations(@AuthenticationPrincipal Jwt jwt) {
        return social.invitationsFor(jwt.getSubject()).stream().map(InvitationDto::of).toList();
    }

    @PostMapping("/invitations/{id}/accept")
    CircleDto accept(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return toDto(social.acceptInvitation(jwt.getSubject(), id));
    }

    @PostMapping("/invitations/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decline(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        social.declineInvitation(jwt.getSubject(), id);
    }

    @DeleteMapping("/circles/{id}/members/{userId}")
    CircleDto removeMember(@AuthenticationPrincipal Jwt jwt, @PathVariable String id, @PathVariable String userId) {
        return toDto(social.removeMember(jwt.getSubject(), id, userId));
    }

    @GetMapping("/tasks/{taskId}/privacy")
    PrivacyDto privacy(@AuthenticationPrincipal Jwt jwt, @PathVariable String taskId) {
        planning.getTask(jwt.getSubject(), taskId); // 404 unless it is the caller's own task
        return toDto(social.privacyOf(jwt.getSubject(), taskId));
    }

    @PutMapping("/tasks/{taskId}/privacy")
    PrivacyDto setPrivacy(@AuthenticationPrincipal Jwt jwt, @PathVariable String taskId,
                          @Valid @RequestBody PrivacyRequest request) {
        planning.getTask(jwt.getSubject(), taskId);
        GoalPrivacy saved = social.setPrivacy(jwt.getSubject(), taskId, Enums.parse(ShareMode.class, request.mode()),
                request.allowedUserIds(),
                request.appearance() == null ? null : Enums.parse(PrivateAppearance.class, request.appearance()));
        return toDto(saved);
    }

    private CircleDto toDto(Circle circle) {
        List<MemberDto> members = circle.members().entrySet().stream()
                .map(e -> identity.findById(e.getKey())
                        .map(u -> new MemberDto(u.id(), u.username(), u.displayName(), e.getValue().name()))
                        .orElse(null))
                .filter(m -> m != null)
                .toList();
        return new CircleDto(circle.id(), circle.name(), members);
    }

    private PrivacyDto toDto(GoalPrivacy privacy) {
        return new PrivacyDto(privacy.taskId(), privacy.mode().name(), privacy.allowedUserIds(),
                privacy.appearance().name());
    }
}
