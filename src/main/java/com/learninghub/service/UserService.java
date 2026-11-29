package com.learninghub.service;

import com.learninghub.dao.UserRepository;
import com.learninghub.model.User;
import com.learninghub.model.dto.LoginRequest;
import com.learninghub.model.dto.RegisterRequest;
import com.learninghub.model.dto.UserResponse;
import com.learninghub.security.TokenService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final UserRepository users;
    private final TokenService tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public UserService(UserRepository users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public UserResponse register(RegisterRequest r) {
        if (users.existsByUsername(r.username())) {
            throw taken();
        }
        try {
            User saved = users.saveAndFlush(new User(r.username(), encoder.encode(r.password()), r.email(), r.contact()));
            return UserResponse.of(saved);
        } catch (DataIntegrityViolationException race) {
            throw taken();
        }
    }

    public TokenService.Token login(LoginRequest r) {
        User user = users.findByUsername(r.username())
                .filter(u -> encoder.matches(r.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password"));
        return tokens.issue(user.getId(), user.getUsername());
    }

    private static ResponseStatusException taken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "That username is already taken");
    }
}
