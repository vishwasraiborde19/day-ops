package com.dayops.model;

import java.util.Set;

/** Privacy setting of one goal (task). */
public record GoalPrivacy(String taskId, String ownerId, ShareMode mode, Set<String> allowedUserIds,
                          PrivateAppearance appearance) {

    public GoalPrivacy {
        allowedUserIds = allowedUserIds == null ? Set.of() : Set.copyOf(allowedUserIds);
    }
}
