package com.etutor.profile.dto;
import jakarta.validation.constraints.*;
import java.util.Set;
import java.util.UUID;
public record TutorProfileRequest(
    @NotBlank @Size(max=120) String fullName,
    @NotBlank @Size(min=40,max=3000) String professionalBio,
    @NotBlank @Size(max=2000) String qualifications,
    @NotNull @Min(0) @Max(80) Integer yearsExperience,
    @Size(max=1500) String areasOfExpertise,
    @NotBlank @Size(max=500) String languages,
    @Min(100) @Max(10000000) int hourlyRatePaise,
    @NotBlank @Size(max=60) String timezone,
    @NotNull @Size(min=1,max=20) Set<@NotNull UUID> subjectIds
) {}
