package com.learninghub.controller;

import com.learninghub.model.dto.LoginRequest;
import com.learninghub.model.dto.RegisterRequest;
import com.learninghub.model.dto.UserResponse;
import com.learninghub.security.TokenService;
import com.learninghub.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/login")
    public TokenService.Token login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }
}
