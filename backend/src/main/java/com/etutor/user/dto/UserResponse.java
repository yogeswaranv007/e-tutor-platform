package com.etutor.user.dto;

import com.etutor.user.Role;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String username,
        Role role,
        Instant createdAt
) {
}
