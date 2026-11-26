package com.etutor.auth.security;

import com.etutor.common.config.AppProperties;
import com.etutor.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long accessExpirationMs;

    public JwtService(AppProperties appProperties) {
        byte[] keyBytes = Decoders.BASE64.decode(appProperties.jwt().secret());
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessExpirationMs = appProperties.jwt().accessExpirationMs();
    }

    public String generateAccessToken(UUID userId, String email, String username, Role role) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(accessExpirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("username", username)
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Claims parseAndValidate(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public JwtUserPrincipal toPrincipal(Claims claims) {
        UUID userId = UUID.fromString(claims.getSubject());
        String email = claims.get("email", String.class);
        String username = claims.get("username", String.class);
        Role role = Role.valueOf(claims.get("role", String.class));
        return new JwtUserPrincipal(userId, email, username, "", role, true);
    }

    public long getAccessExpirationSeconds() {
        return accessExpirationMs / 1000L;
    }
}
