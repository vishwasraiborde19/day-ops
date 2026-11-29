package com.learninghub.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_user", uniqueConstraints = @UniqueConstraint(columnNames = "username"))
public class User {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(nullable = false, length = 50)
    private String username;
    @Column(nullable = false)
    private String passwordHash;
    @Column(nullable = false)
    private String email;
    private String contact;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected User() {
    }

    public User(String username, String passwordHash, String email, String contact) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.contact = contact;
    }

    public UUID getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getEmail() { return email; }
    public String getContact() { return contact; }
}
