package com.etutor.profile.dto;
import jakarta.validation.constraints.*;
import java.util.Set;
import java.util.UUID;
public record StudentProfileRequest(
    @NotBlank @Size(max=120) String fullName,
    @Size(max=100) String academicLevel,
    @Size(max=1000) String learningInterests,
    @Size(max=1000) String learningPreferences,
    @NotBlank @Size(max=60) String timezone,
    @NotNull @Size(max=20) Set<@NotNull UUID> preferredSubjectIds
) {}
