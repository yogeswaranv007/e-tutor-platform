package com.etutor.session;

import java.time.Instant;
import java.util.UUID;

public interface VideoProvider {
    Access access(UUID booking, UUID participant, String displayName, boolean moderator, Instant now, Instant expiresAt);

    record Access(String appId, String roomName, String jwt, Instant expiresAt) {
        @Override public String toString() { return "Video access expiring at " + expiresAt; }
    }
}
