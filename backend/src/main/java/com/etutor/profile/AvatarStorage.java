package com.etutor.profile;

import java.util.Optional;
import java.util.UUID;

interface AvatarStorage {
    void store(UUID owner, byte[] png);
    Optional<byte[]> read(UUID owner);
}
