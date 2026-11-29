package com.learninghub.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;

@ConfigurationProperties("learninghub.jwt")
public record JwtProperties(String secret, Duration ttl) {
}
