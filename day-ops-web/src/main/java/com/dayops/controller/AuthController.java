package com.dayops.controller;

import com.dayops.security.TokenService;
import com.dayops.controller.ApiModels.AuthResponse;
import com.dayops.controller.ApiModels.CreateChildRequest;
import com.dayops.controller.ApiModels.LoginRequest;
import com.dayops.controller.ApiModels.RegisterRequest;
import com.dayops.controller.ApiModels.UserDto;
import com.dayops.service.IdentityService;
import com.dayops.model.User;
import com.dayops.model.exception.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
class AuthController {

    private final IdentityService identity;
    private final TokenService tokens;

    AuthController(IdentityService identity, TokenService tokens) {
        this.identity = identity;
        this.tokens = tokens;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = identity.register(request.username(), request.password(), request.displayName());
        return new AuthResponse(tokens.issue(user), UserDto.of(user));
    }

    @PostMapping("/auth/login")
    AuthResponse login(@Valid @RequestBody LoginRequest request) {
        User user = identity.authenticate(request.username(), request.password());
        return new AuthResponse(tokens.issue(user), UserDto.of(user));
    }

    @GetMapping("/me")
    UserDto me(@AuthenticationPrincipal Jwt jwt) {
        return UserDto.of(identity.findById(jwt.getSubject())
                .orElseThrow(() -> new NotFoundException("User not found")));
    }

    @PostMapping("/children")
    @ResponseStatus(HttpStatus.CREATED)
    UserDto createChild(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateChildRequest request) {
        return UserDto.of(identity.createChild(jwt.getSubject(), request.displayName(), request.username(),
                request.pin()));
    }

    @GetMapping("/children")
    List<UserDto> children(@AuthenticationPrincipal Jwt jwt) {
        return identity.childrenOf(jwt.getSubject()).stream().map(UserDto::of).toList();
    }
}
