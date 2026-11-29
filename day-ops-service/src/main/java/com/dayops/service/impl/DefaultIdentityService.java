package com.dayops.service.impl;

import com.dayops.service.IdentityService;
import com.dayops.model.User;
import com.dayops.dao.UserRepository;
import com.dayops.model.UserType;
import com.dayops.model.exception.BadRequestException;
import com.dayops.model.exception.ConflictException;
import com.dayops.model.exception.ForbiddenException;
import com.dayops.model.Ids;
import com.dayops.model.exception.NotFoundException;
import com.dayops.model.exception.UnauthorizedException;
import com.dayops.model.event.ChildProfileCreated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
class DefaultIdentityService implements IdentityService {

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_]{3,30}$");
    private static final Pattern PIN = Pattern.compile("^[0-9]{4,6}$");
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    /** Used when the username is unknown, so a miss costs the same time as a wrong password. */
    private final String dummyHash = encoder.encode("not-a-real-secret");

    DefaultIdentityService(UserRepository users, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public User register(String username, String password, String displayName) {
        String name = normalizeUsername(username);
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new BadRequestException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        requireDisplayName(displayName);
        ensureUsernameFree(name);
        return users.save(new User(Ids.newId(), name, displayName.trim(), UserType.ADULT, null,
                encoder.encode(password), Instant.now(clock)));
    }

    @Override
    public User authenticate(String username, String secret) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        Optional<User> found = users.findByUsername(name);
        String hash = found.map(User::passwordHash).orElse(dummyHash);
        boolean matches = secret != null && encoder.matches(secret, hash);
        if (found.isEmpty() || !matches) {
            throw new UnauthorizedException("Invalid username or password");
        }
        return found.get();
    }

    @Override
    public User createChild(String guardianId, String displayName, String username, String pin) {
        User guardian = users.findById(guardianId).orElseThrow(() -> new NotFoundException("User not found"));
        if (guardian.type() != UserType.ADULT) {
            throw new ForbiddenException("Only an adult can create a child profile");
        }
        String name = normalizeUsername(username);
        if (pin == null || !PIN.matcher(pin).matches()) {
            throw new BadRequestException("PIN must be 4 to 6 digits");
        }
        requireDisplayName(displayName);
        ensureUsernameFree(name);
        User child = users.save(new User(Ids.newId(), name, displayName.trim(), UserType.CHILD, guardianId,
                encoder.encode(pin), Instant.now(clock)));
        events.publishEvent(new ChildProfileCreated(guardianId, child.id()));
        return child;
    }

    @Override
    public List<User> childrenOf(String guardianId) {
        return users.findByGuardianId(guardianId);
    }

    @Override
    public Optional<User> findById(String id) {
        return users.findById(id);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return username == null ? Optional.empty() : users.findByUsername(username.trim().toLowerCase(Locale.ROOT));
    }

    private String normalizeUsername(String username) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(name).matches()) {
            throw new BadRequestException("Username must be 3 to 30 characters: letters, digits or underscore");
        }
        return name;
    }

    private void requireDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank() || displayName.length() > 60) {
            throw new BadRequestException("Display name is required (max 60 characters)");
        }
    }

    private void ensureUsernameFree(String name) {
        if (users.findByUsername(name).isPresent()) {
            throw new ConflictException("That username is already taken");
        }
    }
}
