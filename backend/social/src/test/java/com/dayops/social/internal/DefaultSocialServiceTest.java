package com.dayops.social.internal;

import com.dayops.identity.IdentityService;
import com.dayops.model.User;
import com.dayops.model.UserType;
import com.dayops.kernel.BadRequestException;
import com.dayops.kernel.ConflictException;
import com.dayops.kernel.ForbiddenException;
import com.dayops.kernel.NotFoundException;
import com.dayops.model.Circle;
import com.dayops.social.CircleRepository;
import com.dayops.model.CircleRole;
import com.dayops.model.GoalPrivacy;
import com.dayops.social.GoalPrivacyRepository;
import com.dayops.model.Invitation;
import com.dayops.social.InvitationRepository;
import com.dayops.model.PrivateAppearance;
import com.dayops.model.ShareMode;
import com.dayops.model.Visibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultSocialServiceTest {

    private final Map<String, Circle> circleStore = new HashMap<>();
    private final Map<String, GoalPrivacy> privacyStore = new HashMap<>();
    private final Map<String, Invitation> invitationStore = new HashMap<>();
    private DefaultSocialService social;
    private Circle family;

    private User alex;
    private User sam;
    private User mia;
    private User zed;

    private static User user(String id, UserType type, String guardian) {
        return new User(id, id, id, type, guardian, "hash", Instant.now());
    }

    @BeforeEach
    void setUp() {
        alex = user("alex", UserType.ADULT, null);
        sam = user("sam", UserType.ADULT, null);
        mia = user("mia", UserType.CHILD, "alex");
        zed = user("zed", UserType.ADULT, null);

        IdentityService identity = mock(IdentityService.class);
        for (User u : List.of(alex, sam, mia, zed)) {
            when(identity.findById(u.id())).thenReturn(Optional.of(u));
            when(identity.findByUsername(u.username())).thenReturn(Optional.of(u));
        }
        CircleRepository circles = new CircleRepository() {
            public Circle save(Circle c) {
                circleStore.put(c.id(), c.copy());
                return c.copy();
            }

            public Optional<Circle> findById(String id) {
                return Optional.ofNullable(circleStore.get(id)).map(Circle::copy);
            }

            public List<Circle> findByMember(String userId) {
                return circleStore.values().stream().filter(c -> c.has(userId)).map(Circle::copy).toList();
            }
        };
        GoalPrivacyRepository privacies = new GoalPrivacyRepository() {
            public GoalPrivacy save(GoalPrivacy p) {
                privacyStore.put(p.taskId(), p);
                return p;
            }

            public Optional<GoalPrivacy> findByTaskId(String taskId) {
                return Optional.ofNullable(privacyStore.get(taskId));
            }

            public void deleteByTaskId(String taskId) {
                privacyStore.remove(taskId);
            }
        };
        InvitationRepository invitations = new InvitationRepository() {
            public Invitation save(Invitation i) {
                invitationStore.put(i.id(), i);
                return i;
            }

            public Optional<Invitation> findById(String id) {
                return Optional.ofNullable(invitationStore.get(id));
            }

            public List<Invitation> findPendingByInvitee(String inviteeId) {
                return invitationStore.values().stream().filter(i -> i.inviteeId().equals(inviteeId)
                        && i.status() == Invitation.Status.PENDING).toList();
            }

            public boolean pendingExists(String circleId, String inviteeId) {
                return findPendingByInvitee(inviteeId).stream().anyMatch(i -> i.circleId().equals(circleId));
            }
        };
        social = new DefaultSocialService(circles, privacies, invitations, identity, ShareMode.SHARED_ALL);

        family = social.createCircle("alex", "Family");
        Invitation toSam = social.invite("alex", family.id(), "sam", CircleRole.FRIEND);
        social.acceptInvitation("sam", toSam.id());
        social.addChild("alex", family.id(), "mia");
    }

    @Test
    void anInvitedPersonJoinsOnlyAfterAccepting() {
        Invitation invitation = social.invite("alex", family.id(), "zed", CircleRole.FRIEND);

        assertThat(social.circlesOf("zed")).isEmpty();
        assertThat(social.invitationsFor("zed")).extracting(Invitation::id).containsExactly(invitation.id());

        Circle joined = social.acceptInvitation("zed", invitation.id());

        assertThat(joined.roleOf("zed")).isEqualTo(CircleRole.FRIEND);
        assertThat(social.invitationsFor("zed")).isEmpty();
    }

    @Test
    void aDeclinedInvitationLeavesTheCircleUnchanged() {
        Invitation invitation = social.invite("alex", family.id(), "zed", CircleRole.FRIEND);

        social.declineInvitation("zed", invitation.id());

        assertThat(social.circlesOf("zed")).isEmpty();
        assertThat(social.invitationsFor("zed")).isEmpty();
        assertThatThrownBy(() -> social.acceptInvitation("zed", invitation.id()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void onlyTheInviteeCanAnswerAndDuplicatesAreRefused() {
        Invitation invitation = social.invite("alex", family.id(), "zed", CircleRole.FRIEND);

        assertThatThrownBy(() -> social.acceptInvitation("sam", invitation.id()))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> social.invite("alex", family.id(), "zed", CircleRole.FRIEND))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> social.invite("alex", family.id(), "sam", CircleRole.FRIEND))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> social.invite("alex", family.id(), "mia", CircleRole.FRIEND))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void ownerAlwaysSeesOwnGoalInFull() {
        social.setPrivacy("sam", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.HIDDEN);
        assertThat(social.visibility("sam", "sam", "t1")).isEqualTo(Visibility.FULL);
    }

    @Test
    void goalsAreSharedWithTheCircleByDefault() {
        assertThat(social.visibility("alex", "sam", "t1")).isEqualTo(Visibility.FULL);
    }

    @Test
    void privateGoalShowsStatusOnlyWhenOwnerChoseThat() {
        social.setPrivacy("sam", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.STATUS_ONLY);
        assertThat(social.visibility("alex", "sam", "t1")).isEqualTo(Visibility.STATUS_ONLY);
    }

    @Test
    void privateGoalIsHiddenWhenOwnerChoseThat() {
        social.setPrivacy("sam", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.HIDDEN);
        assertThat(social.visibility("alex", "sam", "t1")).isEqualTo(Visibility.HIDDEN);
    }

    @Test
    void parentSeesChildGoalsEvenWhenPrivate() {
        social.setPrivacy("mia", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.HIDDEN);
        assertThat(social.visibility("alex", "mia", "t1")).isEqualTo(Visibility.FULL);
    }

    @Test
    void friendDoesNotSeeChildsPrivateGoal() {
        social.setPrivacy("mia", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.HIDDEN);
        assertThat(social.visibility("sam", "mia", "t1")).isEqualTo(Visibility.HIDDEN);
    }

    @Test
    void selectedModeOnlyRevealsToListedPeople() {
        social.setPrivacy("alex", "t1", ShareMode.SELECTED, Set.of("sam"), PrivateAppearance.HIDDEN);
        assertThat(social.visibility("sam", "alex", "t1")).isEqualTo(Visibility.FULL);
        assertThat(social.visibility("mia", "alex", "t1")).isEqualTo(Visibility.HIDDEN);
    }

    @Test
    void peopleOutsideAnyCommonCircleSeeNothing() {
        assertThat(social.visibility("zed", "alex", "t1")).isEqualTo(Visibility.HIDDEN);
    }

    @Test
    void cannotShareWithSomeoneOutsideYourCircles() {
        assertThatThrownBy(() -> social.setPrivacy("alex", "t1", ShareMode.SELECTED, Set.of("zed"),
                PrivateAppearance.HIDDEN)).hasMessageContaining("circles");
    }

    @Test
    void onlyParentsCanAddMembers() {
        assertThatThrownBy(() -> social.invite("sam", family.id(), "zed", CircleRole.FRIEND))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void aChildCanOnlyBeAddedByTheirGuardian() {
        Circle other = social.createCircle("zed", "Zed's group");
        assertThatThrownBy(() -> social.addChild("zed", other.id(), "mia"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void childrenCannotCreateCircles() {
        assertThatThrownBy(() -> social.createCircle("mia", "Mine")).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void lastParentCannotLeave() {
        assertThatThrownBy(() -> social.removeMember("alex", family.id(), "alex"))
                .hasMessageContaining("at least one parent");
    }

    @Test
    void deletingATaskDropsItsPrivacySetting() {
        social.setPrivacy("sam", "t1", ShareMode.PRIVATE, Set.of(), PrivateAppearance.HIDDEN);
        social.onTaskDeleted(new com.dayops.kernel.events.TaskDeleted("sam", "t1"));
        assertThat(privacyStore).doesNotContainKey("t1");
    }
}
