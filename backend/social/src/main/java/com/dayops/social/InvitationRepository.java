package com.dayops.social;

import com.dayops.model.Invitation;
import java.util.List;
import java.util.Optional;

/** Storage contract owned by social. */
public interface InvitationRepository {

    Invitation save(Invitation invitation);

    Optional<Invitation> findById(String id);

    List<Invitation> findPendingByInvitee(String inviteeId);

    boolean pendingExists(String circleId, String inviteeId);
}
