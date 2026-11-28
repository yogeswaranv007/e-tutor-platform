package com.etutor.profile.dto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record StudentProfileResponse(UUID id, UUID userId, String fullName, String avatarUrl, String academicLevel, String learningInterests, String learningPreferences, String timezone, List<SubjectResponse> preferredSubjects, Instant createdAt, Instant updatedAt) {}
