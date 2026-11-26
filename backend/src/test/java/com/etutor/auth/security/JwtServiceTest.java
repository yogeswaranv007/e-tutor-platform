package com.etutor.auth.security;

import com.etutor.common.config.AppProperties;
import com.etutor.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItaW50ZWdyYXRpb24tdGVzdHMtMjU2LWJpdHM=";

    private final JwtService jwtService = new JwtService(new AppProperties(
            new AppProperties.Jwt(SECRET, 900_000L, 7L),
            new AppProperties.Cors(List.of("http://localhost:5173")),
            new AppProperties.Cookie(false)
    ));

    @Test
    void generateAndParseTokenRoundTrip() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateAccessToken(userId, "alice@example.com", "alice", Role.STUDENT);

        Claims claims = jwtService.parseAndValidate(token);
        JwtUserPrincipal principal = jwtService.toPrincipal(claims);

        assertThat(principal.id()).isEqualTo(userId);
        assertThat(principal.email()).isEqualTo("alice@example.com");
        assertThat(principal.username()).isEqualTo("alice");
        assertThat(principal.role()).isEqualTo(Role.STUDENT);
        assertThat(jwtService.getAccessExpirationSeconds()).isEqualTo(900L);
    }

    @Test
    void tamperedTokenThrowsJwtException() {
        String token = jwtService.generateAccessToken(UUID.randomUUID(), "bob@example.com", "bob", Role.TUTOR);
        String tampered = token.substring(0, token.length() - 4) + "XXXX";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }
}
