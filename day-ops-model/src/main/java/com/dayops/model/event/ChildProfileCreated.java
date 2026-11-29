package com.dayops.model.event;

/** Published by identity when a parent creates a child profile. */
public record ChildProfileCreated(String guardianId, String childId) {
}
