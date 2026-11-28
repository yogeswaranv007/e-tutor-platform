package com.etutor.profile;

import com.etutor.user.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;
    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;
    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;
    @Column(name = "academic_level", length = 100)
    private String academicLevel;
    @Column(name = "learning_interests", length = 1000)
    private String learningInterests;
    @Column(name = "learning_preferences", length = 1000)
    private String learningPreferences;
    @Column(nullable = false, length = 60)
    private String timezone;
    @ManyToMany
    @JoinTable(name = "student_preferred_subjects", joinColumns = @JoinColumn(name = "student_profile_id"), inverseJoinColumns = @JoinColumn(name = "subject_id"))
    @OrderBy("name ASC")
    private Set<Subject> preferredSubjects = new LinkedHashSet<>();
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StudentProfile() {}
    public StudentProfile(User user) { this.user = user; }
    @PrePersist void create() { var now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void updateTimestamp() { updatedAt = Instant.now(); }
    public void update(String fullName, String academicLevel, String interests, String preferences, String timezone, Set<Subject> subjects) {
        this.fullName = fullName; this.academicLevel = academicLevel; this.learningInterests = interests;
        this.learningPreferences = preferences; this.timezone = timezone; this.preferredSubjects.clear(); this.preferredSubjects.addAll(subjects);
    }
    public UUID getId() { return id; } public User getUser() { return user; } public String getFullName() { return fullName; }
    public String getAvatarUrl() { return avatarUrl; } public String getAcademicLevel() { return academicLevel; }
    void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getLearningInterests() { return learningInterests; } public String getLearningPreferences() { return learningPreferences; }
    public String getTimezone() { return timezone; } public Set<Subject> getPreferredSubjects() { return preferredSubjects; }
    public Instant getCreatedAt() { return createdAt; } public Instant getUpdatedAt() { return updatedAt; }
}
