package com.learninghub.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/** Issues and verifies HS256 tokens whose subject is the user id. */
@Service
public class TokenService {
    public record Token(String token, long expiresInSeconds) {
    }

    private final SecretKey key;
    private final JwtProperties props;

    public TokenService(JwtProperties props) {
        this.props = props;
        this.key = Keys.hmacShaKeyFor(props.secret().getBytes(StandardCharsets.UTF_8));
    }

    public Token issue(UUID userId, String username) {
        Instant now = Instant.now();
        String token = Jwts.builder()
                .subject(userId.toString())
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(props.ttl())))
                .signWith(key)
                .compact();
        return new Token(token, props.ttl().toSeconds());
    }

    /** The user id inside a valid, unexpired token; empty for anything else. */
    public Optional<UUID> verify(String token) {
        try {
            String subject = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject();
            return Optional.of(UUID.fromString(subject));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
