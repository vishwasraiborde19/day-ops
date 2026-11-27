package com.dayops.kernel.events;

/** Published by identity when a parent creates a child profile. */
public record ChildProfileCreated(String guardianId, String childId) {
}
