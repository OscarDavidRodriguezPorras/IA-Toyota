package com.toyota.diagnostico.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Bootstrap bootstrap) {

    public record Jwt(String secret, long ttlMinutes) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Bootstrap(String adminUsername, String adminPassword, String adminEmail) {
    }
}
