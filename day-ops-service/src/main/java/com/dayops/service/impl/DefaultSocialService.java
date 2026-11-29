package com.dayops.service.impl;

import com.dayops.service.IdentityService;
import com.dayops.model.User;
import com.dayops.model.UserType;
import com.dayops.model.exception.BadRequestException;
import com.dayops.model.exception.ConflictException;
import com.dayops.model.exception.ForbiddenException;
import com.dayops.model.Ids;
import com.dayops.model.exception.NotFoundException;
import com.dayops.model.event.ChildProfileCreated;
import com.dayops.model.event.TaskDeleted;
import com.dayops.model.Circle;
import com.dayops.dao.CircleRepository;
import com.dayops.model.CircleRole;
import com.dayops.model.GoalPrivacy;
import com.dayops.dao.GoalPrivacyRepository;
import com.dayops.model.Invitation;
import com.dayops.dao.InvitationRepository;
import com.dayops.model.Peer;
import com.dayops.model.PrivateAppearance;
import com.dayops.model.ShareMode;
import com.dayops.service.SocialService;
import com.dayops.model.Visibility;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@ConditionalOnProperty(prefix = "dayops.social", name = "enabled", havingValue = "true", matchIfMissing = true)
class DefaultSocialService implements SocialService {

    private final CircleRepository circles;
    private final GoalPrivacyRepository privacies;
    private final InvitationRepository invitations;
    private final IdentityService identity;
    private final ShareMode defaultMode;

    DefaultSocialService(CircleRepository circles, GoalPrivacyRepository privacies, InvitationRepository invitations,
                         IdentityService identity,
                         @Value("${dayops.social.default-share-mode:SHARED_ALL}") ShareMode defaultMode) {
        this.circles = circles;
        this.privacies = privacies;
        this.invitations = invitations;
        this.identity = identity;
        this.defaultMode = defaultMode;
    }

    // ---------------------------------------------------------------- circles

    @Override
    public Circle createCircle(String actorId, String name) {
        User actor = user(actorId);
        if (actor.type() != UserType.ADULT) {
            throw new ForbiddenException("Only an adult can create a circle");
        }
        if (name == null || name.isBlank() || name.length() > 60) {
            throw new BadRequestException("Circle name is required (max 60 characters)");
        }
        Circle circle = new Circle(Ids.newId(), name.trim());
        circle.members().put(actorId, CircleRole.PARENT);
        return circles.save(circle);
    }

    @Override
    public List<Circle> circlesOf(String userId) {
        return circles.findByMember(userId);
    }

    @Override
    public Circle addChild(String actorId, String circleId, String username) {
        Circle circle = circleWhereParent(actorId, circleId);
        User target = identity.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("No user with that username"));
        if (target.type() != UserType.CHILD || !actorId.equals(target.guardianId())) {
            throw new ForbiddenException("A child can only be added by their parent");
        }
        if (circle.has(target.id())) {
            throw new ConflictException("That person is already in this circle");
        }
        circle.members().put(target.id(), CircleRole.CHILD);
        return circles.save(circle);
    }

    @Override
    public Invitation invite(String actorId, String circleId, String username, CircleRole role) {
        Circle circle = circleWhereParent(actorId, circleId);
        if (role == null || role == CircleRole.CHILD) {
            throw new BadRequestException("Invite an adult as a parent or a friend");
        }
        User target = identity.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("No user with that username"));
        if (target.type() != UserType.ADULT) {
            throw new BadRequestException("Child profiles are added by their parent");
        }
        if (circle.has(target.id())) {
            throw new ConflictException("That person is already in this circle");
        }
        if (invitations.pendingExists(circleId, target.id())) {
            throw new ConflictException("That person has already been invited");
        }
        String inviterName = user(actorId).displayName();
        Invitation invitation = invitations.save(new Invitation(Ids.newId(), circle.id(), circle.name(), actorId,
                inviterName, target.id(), role, Invitation.Status.PENDING));
        return invitation;
    }

    @Override
    public List<Invitation> invitationsFor(String userId) {
        return invitations.findPendingByInvitee(userId);
    }

    @Override
    public Circle acceptInvitation(String userId, String invitationId) {
        Invitation invitation = pendingFor(userId, invitationId);
        Circle circle = circles.findById(invitation.circleId())
                .orElseThrow(() -> new NotFoundException("That circle no longer exists"));
        circle.members().putIfAbsent(userId, invitation.role());
        Circle saved = circles.save(circle);
        invitations.save(invitation.withStatus(Invitation.Status.ACCEPTED));
        return saved;
    }

    @Override
    public void declineInvitation(String userId, String invitationId) {
        invitations.save(pendingFor(userId, invitationId).withStatus(Invitation.Status.DECLINED));
    }

    @Override
    public Circle removeMember(String actorId, String circleId, String memberId) {
        Circle circle = circles.findById(circleId).filter(c -> c.has(actorId))
                .orElseThrow(() -> new NotFoundException("Circle not found"));
        if (!circle.has(memberId)) {
            throw new NotFoundException("That person is not in this circle");
        }
        boolean leaving = actorId.equals(memberId);
        if (!leaving && circle.roleOf(actorId) != CircleRole.PARENT) {
            throw new ForbiddenException("Only a parent can remove other members");
        }
        if (circle.roleOf(memberId) == CircleRole.PARENT) {
            long parents = circle.members().values().stream().filter(r -> r == CircleRole.PARENT).count();
            if (parents <= 1) {
                throw new ConflictException("A circle needs at least one parent");
            }
        }
        circle.members().remove(memberId);
        return circles.save(circle);
    }

    @Override
    public List<Peer> peersOf(String userId) {
        Map<String, CircleRole> peers = new LinkedHashMap<>();
        for (Circle circle : circles.findByMember(userId)) {
            circle.members().forEach((id, role) -> {
                if (!id.equals(userId)) {
                    peers.merge(id, role, DefaultSocialService::moreTrusted);
                }
            });
        }
        return peers.entrySet().stream().map(e -> new Peer(e.getKey(), e.getValue())).toList();
    }

    // ---------------------------------------------------------------- privacy

    @Override
    public GoalPrivacy privacyOf(String ownerId, String taskId) {
        return privacies.findByTaskId(taskId)
                .filter(p -> p.ownerId().equals(ownerId))
                .orElseGet(() -> defaultPrivacy(ownerId, taskId));
    }

    @Override
    public GoalPrivacy setPrivacy(String ownerId, String taskId, ShareMode mode, Set<String> allowedUserIds,
                                  PrivateAppearance appearance) {
        if (mode == null) {
            throw new BadRequestException("A share mode is required");
        }
        Set<String> allowed = mode == ShareMode.SELECTED && allowedUserIds != null ? allowedUserIds : Set.of();
        Set<String> peerIds = peersOf(ownerId).stream().map(Peer::userId).collect(java.util.stream.Collectors.toSet());
        if (!peerIds.containsAll(allowed)) {
            throw new BadRequestException("You can only share with people in your circles");
        }
        return privacies.save(new GoalPrivacy(taskId, ownerId, mode, allowed,
                appearance == null ? PrivateAppearance.STATUS_ONLY : appearance));
    }

    @Override
    public Visibility visibility(String viewerId, String ownerId, String taskId) {
        if (viewerId.equals(ownerId)) {
            return Visibility.FULL;
        }
        List<Circle> shared = circles.findByMember(viewerId).stream().filter(c -> c.has(ownerId)).toList();
        if (shared.isEmpty()) {
            return Visibility.HIDDEN;
        }
        boolean viewerIsParentOfOwner = shared.stream().anyMatch(c ->
                c.roleOf(viewerId) == CircleRole.PARENT && c.roleOf(ownerId) == CircleRole.CHILD);
        if (viewerIsParentOfOwner) {
            return Visibility.FULL;
        }
        GoalPrivacy privacy = privacyOf(ownerId, taskId);
        boolean allowed = switch (privacy.mode()) {
            case SHARED_ALL -> true;
            case SELECTED -> privacy.allowedUserIds().contains(viewerId);
            case PRIVATE -> false;
        };
        if (allowed) {
            return Visibility.FULL;
        }
        return privacy.appearance() == PrivateAppearance.HIDDEN ? Visibility.HIDDEN : Visibility.STATUS_ONLY;
    }

    // ---------------------------------------------------------------- reactions to other modules

    /** A new child profile joins the guardian's first circle (a "Family" circle is created if needed). */
    @EventListener
    void onChildProfileCreated(ChildProfileCreated event) {
        Circle circle = circles.findByMember(event.guardianId()).stream()
                .filter(c -> c.roleOf(event.guardianId()) == CircleRole.PARENT)
                .findFirst()
                .orElseGet(() -> {
                    Circle family = new Circle(Ids.newId(), "Family");
                    family.members().put(event.guardianId(), CircleRole.PARENT);
                    return family;
                });
        circle.members().put(event.childId(), CircleRole.CHILD);
        circles.save(circle);
    }

    @EventListener
    void onTaskDeleted(TaskDeleted event) {
        privacies.deleteByTaskId(event.taskId());
    }

    // ---------------------------------------------------------------- helpers

    private GoalPrivacy defaultPrivacy(String ownerId, String taskId) {
        return new GoalPrivacy(taskId, ownerId, defaultMode, Set.of(), PrivateAppearance.STATUS_ONLY);
    }

    private Circle circleWhereParent(String actorId, String circleId) {
        Circle circle = circles.findById(circleId).filter(c -> c.has(actorId))
                .orElseThrow(() -> new NotFoundException("Circle not found"));
        if (circle.roleOf(actorId) != CircleRole.PARENT) {
            throw new ForbiddenException("Only a parent of this circle can do that");
        }
        return circle;
    }

    private Invitation pendingFor(String userId, String invitationId) {
        return invitations.findById(invitationId)
                .filter(i -> i.inviteeId().equals(userId) && i.status() == Invitation.Status.PENDING)
                .orElseThrow(() -> new NotFoundException("Invitation not found"));
    }

    private User user(String id) {
        return identity.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    /** When someone appears in several circles, prefer CHILD, then PARENT, so lanes label kids as kids. */
    private static CircleRole moreTrusted(CircleRole a, CircleRole b) {
        if (a == CircleRole.CHILD || b == CircleRole.CHILD) {
            return CircleRole.CHILD;
        }
        if (a == CircleRole.PARENT || b == CircleRole.PARENT) {
            return CircleRole.PARENT;
        }
        return CircleRole.FRIEND;
    }
}
