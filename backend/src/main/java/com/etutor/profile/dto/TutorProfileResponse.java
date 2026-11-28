package com.etutor.profile.dto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record TutorProfileResponse(UUID id, UUID userId, String fullName, String avatarUrl, String professionalBio, String qualifications, int yearsExperience, String areasOfExpertise, String languages, int hourlyRatePaise, String timezone, List<SubjectResponse> subjects, Instant createdAt, Instant updatedAt) {}
