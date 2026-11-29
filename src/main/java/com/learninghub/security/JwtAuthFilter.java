package com.learninghub.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/** Requires a valid Bearer token on /api/learning/** and exposes the user id as a request attribute. */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    public static final String USER_ID = "learninghub.userId";

    private final TokenService tokens;

    public JwtAuthFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/learning/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        Optional<UUID> user = header != null && header.startsWith("Bearer ")
                ? tokens.verify(header.substring(7)) : Optional.empty();
        if (user.isEmpty()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Log in first");
            return;
        }
        request.setAttribute(USER_ID, user.get());
        chain.doFilter(request, response);
    }
}
