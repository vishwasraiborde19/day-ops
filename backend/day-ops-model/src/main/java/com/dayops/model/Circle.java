package com.dayops.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A group of people who plan together (a family, a group of friends). */
public final class Circle {

    private final String id;
    private String name;
    private final Map<String, CircleRole> members = new LinkedHashMap<>();

    public Circle(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    /** Live map of userId to role. */
    public Map<String, CircleRole> members() {
        return members;
    }

    public boolean has(String userId) {
        return members.containsKey(userId);
    }

    public CircleRole roleOf(String userId) {
        return members.get(userId);
    }

    public Circle copy() {
        Circle copy = new Circle(id, name);
        copy.members.putAll(members);
        return copy;
    }
}
