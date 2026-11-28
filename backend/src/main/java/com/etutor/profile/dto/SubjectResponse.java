package com.etutor.profile.dto;
import com.etutor.profile.Subject;
import java.util.UUID;
public record SubjectResponse(UUID id, String name, String slug, String description) {
    public static SubjectResponse from(Subject subject) { return new SubjectResponse(subject.getId(), subject.getName(), subject.getSlug(), subject.getDescription()); }
}
