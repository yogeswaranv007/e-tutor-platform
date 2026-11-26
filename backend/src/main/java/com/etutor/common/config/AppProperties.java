package com.etutor.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Cors cors,
        Cookie cookie
) {
    public record Jwt(
            String secret,
            long accessExpirationMs,
            long refreshExpirationDays
    ) {
    }

    public record Cors(
            List<String> allowedOrigins
    ) {
    }

    public record Cookie(
            boolean secure
    ) {
    }
}
