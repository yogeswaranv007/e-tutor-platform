package com.etutor.session;

import com.etutor.common.exception.ApiException;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

@Component
class JaasVideoProvider implements VideoProvider {
    private final String appId;
    private final String keyId;
    private final RSAPrivateKey key;

    JaasVideoProvider(@Value("${app.jaas.app-id:}") String appId,
                      @Value("${app.jaas.key-id:}") String keyId,
                      @Value("${app.jaas.private-key-base64:}") String privateKey) {
        this.appId = appId;
        this.keyId = keyId;
        this.key = loadKey(appId, keyId, privateKey);
    }

    private static RSAPrivateKey loadKey(String appId, String keyId, String encoded) {
        if (!appId.matches("vpaas-magic-cookie-[a-zA-Z0-9-]+")
                || !keyId.matches(java.util.regex.Pattern.quote(appId) + "/[a-zA-Z0-9_-]+")) return null;
        try {
            var spec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(encoded));
            var key = (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);
            return key.getModulus().bitLength() >= 2048 ? key : null;
        } catch (java.security.GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public Access access(UUID booking, UUID participant, String displayName, boolean moderator, Instant now, Instant expiresAt) {
        if (key == null) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Classroom unavailable",
                "Video classrooms are unavailable. Please try again later.");
        String room = "etutor-" + booking;
        var context = Map.of(
                "user", Map.of("id", participant.toString(), "name", displayName, "moderator", Boolean.toString(moderator)),
                "room", Map.of("regex", false),
                "features", Map.of("recording", "false", "livestreaming", "false", "transcription", "false",
                        "outbound-call", "false", "file-upload", "false"));
        String jwt = Jwts.builder().header().keyId(keyId).type("JWT").and()
                .issuer("chat").subject(appId).audience().add("jitsi").and()
                .issuedAt(Date.from(now)).notBefore(Date.from(now.minusSeconds(10))).expiration(Date.from(expiresAt))
                .claim("room", room).claim("context", context).signWith(key, Jwts.SIG.RS256).compact();
        return new Access(appId, appId + "/" + room, jwt, expiresAt);
    }
}
