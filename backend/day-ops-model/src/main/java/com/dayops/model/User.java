package com.dayops.model;

import java.time.Instant;

/**
 * A person using the app. For a child, {@code passwordHash} holds the hash of the child's PIN
 * and {@code guardianId} points at the adult who created the profile.
 */
public record User(String id,
                   String username,
                   String displayName,
                   UserType type,
                   String guardianId,
                   String passwordHash,
                   Instant createdAt) {

    /** Never print the hash, even by accident in a log line. */
    @Override
    public String toString() {
        return "User[id=" + id + ", username=" + username + ", type=" + type + "]";
    }
}
