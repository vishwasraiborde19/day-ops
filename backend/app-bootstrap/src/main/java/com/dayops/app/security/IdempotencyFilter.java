package com.dayops.app.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Makes retried POST requests safe. A client that sends the same {@code Idempotency-Key} for the same user, path
 * and method gets the first successful response replayed instead of the action running twice.
 * Only successful responses are remembered, so a failed attempt can be retried for real.
 */
public class IdempotencyFilter extends OncePerRequestFilter {

    static final String HEADER = "Idempotency-Key";
    static final String REPLAY_HEADER = "Idempotent-Replay";
    private static final int PURGE_THRESHOLD = 10_000;

    private record Stored(int status, String contentType, byte[] body, Instant at) {
    }

    private static final class Slot {
        private Stored stored;
    }

    private final Map<String, Slot> slots = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;

    public IdempotencyFilter(Duration ttl, Clock clock) {
        this.ttl = ttl;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (key == null || key.isBlank() || !HttpMethod.POST.matches(request.getMethod())
                || auth == null || !auth.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }

        purgeExpiredIfLarge();
        String id = auth.getName() + "|" + request.getRequestURI() + "|" + key.trim();
        Slot slot = slots.computeIfAbsent(id, k -> new Slot());
        synchronized (slot) {
            if (slot.stored != null && !expired(slot.stored)) {
                replay(slot.stored, response);
                return;
            }
            ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
            chain.doFilter(request, wrapper);
            int status = wrapper.getStatus();
            if (status >= 200 && status < 300) {
                slot.stored = new Stored(status, wrapper.getContentType(), wrapper.getContentAsByteArray(),
                        clock.instant());
            } else {
                slots.remove(id, slot);
            }
            wrapper.copyBodyToResponse();
        }
    }

    private void replay(Stored stored, HttpServletResponse response) throws IOException {
        response.setStatus(stored.status());
        if (stored.contentType() != null) {
            response.setContentType(stored.contentType());
        }
        response.setHeader(REPLAY_HEADER, "true");
        response.getOutputStream().write(stored.body());
    }

    private boolean expired(Stored stored) {
        return stored.at().plus(ttl).isBefore(clock.instant());
    }

    private void purgeExpiredIfLarge() {
        if (slots.size() > PURGE_THRESHOLD) {
            slots.entrySet().removeIf(e -> e.getValue().stored != null && expired(e.getValue().stored));
        }
    }
}
