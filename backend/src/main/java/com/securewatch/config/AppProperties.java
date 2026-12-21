package com.securewatch.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("securewatch")
public record AppProperties(Jwt jwt, Cookie cookie, Cors cors, Login login, Seed seed, boolean demoMode) {

    public record Jwt(String secret, Duration ttl) {}

    public record Cookie(boolean secure) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Login(int maxAttempts, int maxAttemptsPerIp, Duration window) {}

    public record Seed(boolean enabled, String adminPassword, String analystPassword) {}
}
