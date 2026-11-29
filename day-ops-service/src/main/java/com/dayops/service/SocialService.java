package com.dayops.service;

import com.dayops.model.Circle;
import com.dayops.model.CircleRole;
import com.dayops.model.GoalPrivacy;
import com.dayops.model.Invitation;
import com.dayops.model.Peer;
import com.dayops.model.PrivateAppearance;
import com.dayops.model.ShareMode;
import com.dayops.model.Visibility;

import java.util.List;
import java.util.Set;

/** Public API of the social module: circles, who may see what. */
public interface SocialService {

    Circle createCircle(String actorId, String name);

    List<Circle> circlesOf(String userId);

    /** A parent adds their own child profile (found by username) straight into the circle. */
    Circle addChild(String actorId, String circleId, String username);

    /** A parent of the circle invites an adult (found by username). They join only when they accept. */
    Invitation invite(String actorId, String circleId, String username, CircleRole role);

    /** Invitations waiting for the answer of this user. */
    List<Invitation> invitationsFor(String userId);

    /** Joins the circle. Only the invitee may answer. */
    Circle acceptInvitation(String userId, String invitationId);

    void declineInvitation(String userId, String invitationId);

    /** A parent may remove others; anyone may leave. The last parent cannot leave. */
    Circle removeMember(String actorId, String circleId, String memberId);

    /** Everyone sharing a circle with the user (not including the user). */
    List<Peer> peersOf(String userId);

    GoalPrivacy privacyOf(String ownerId, String taskId);

    /** {@code allowedUserIds} must all be peers of the owner. */
    GoalPrivacy setPrivacy(String ownerId, String taskId, ShareMode mode, Set<String> allowedUserIds,
                           PrivateAppearance appearance);

    /** What {@code viewerId} may see of the goal {@code taskId} owned by {@code ownerId}. */
    Visibility visibility(String viewerId, String ownerId, String taskId);
}
