package com.dayops.model;

/** Someone who shares at least one circle with the asking user, with their role in that circle. */
public record Peer(String userId, CircleRole role) {
}
