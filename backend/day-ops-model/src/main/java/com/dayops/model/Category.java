package com.dayops.model;

import java.time.Instant;

public final class Category {

    private final String id;
    private final String ownerId;
    private String name;
    private final Instant createdAt;

    public Category(String id, String ownerId, String name, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.name = name;
        this.createdAt = createdAt;
    }

    public String id() {
        return id;
    }

    public String ownerId() {
        return ownerId;
    }

    public String name() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Category copy() {
        return new Category(id, ownerId, name, createdAt);
    }
}
