package com.dayops.model;

/** An offer to join a circle. The invitee decides; nothing changes in the circle until they accept. */
public record Invitation(String id, String circleId, String circleName, String inviterId, String inviterName,
                         String inviteeId, CircleRole role, Status status) {

    public enum Status {
        PENDING,
        ACCEPTED,
        DECLINED
    }

    public Invitation withStatus(Status newStatus) {
        return new Invitation(id, circleId, circleName, inviterId, inviterName, inviteeId, role, newStatus);
    }
}
