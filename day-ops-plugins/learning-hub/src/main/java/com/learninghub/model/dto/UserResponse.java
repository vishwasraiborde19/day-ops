package com.learninghub.model.dto;

import com.learninghub.model.User;

import java.util.UUID;

/** What the API says about a user. Never includes the password hash. */
public record UserResponse(UUID id, String username, String email, String contact) {
    public static UserResponse of(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getContact());
    }
}
