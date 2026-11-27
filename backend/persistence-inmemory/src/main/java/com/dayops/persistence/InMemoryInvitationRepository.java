package com.dayops.persistence;

import com.dayops.model.Invitation;
import com.dayops.social.InvitationRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
class InMemoryInvitationRepository implements InvitationRepository {

    private final Map<String, Invitation> byId = new ConcurrentHashMap<>();

    @Override
    public Invitation save(Invitation invitation) {
        byId.put(invitation.id(), invitation);
        return invitation;
    }

    @Override
    public Optional<Invitation> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public List<Invitation> findPendingByInvitee(String inviteeId) {
        return byId.values().stream()
                .filter(i -> i.inviteeId().equals(inviteeId) && i.status() == Invitation.Status.PENDING)
                .toList();
    }

    @Override
    public boolean pendingExists(String circleId, String inviteeId) {
        return byId.values().stream().anyMatch(i -> i.circleId().equals(circleId)
                && i.inviteeId().equals(inviteeId) && i.status() == Invitation.Status.PENDING);
    }
}
