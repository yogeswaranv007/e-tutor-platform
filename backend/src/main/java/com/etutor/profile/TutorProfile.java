package com.etutor.profile;

import com.etutor.user.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "tutor_profiles")
public class TutorProfile {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false, unique = true) private User user;
    @Column(name = "full_name", nullable = false, length = 120) private String fullName;
    @Column(name = "avatar_url", length = 500) private String avatarUrl;
    @Column(name = "professional_bio", nullable = false, length = 3000) private String professionalBio;
    @Column(nullable = false, length = 2000) private String qualifications;
    @Column(name = "years_experience", nullable = false) private int yearsExperience;
    @Column(name = "areas_of_expertise", length = 1500) private String areasOfExpertise;
    @Column(nullable = false, length = 500) private String languages;
    @Column(name = "hourly_rate_paise", nullable = false) private int hourlyRatePaise;
    @Column(nullable = false, length = 60) private String timezone;
    @ManyToMany @JoinTable(name = "tutor_subjects", joinColumns = @JoinColumn(name = "tutor_profile_id"), inverseJoinColumns = @JoinColumn(name = "subject_id"))
    @OrderBy("name ASC") private Set<Subject> subjects = new LinkedHashSet<>();
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected TutorProfile() {}
    public TutorProfile(User user) { this.user = user; }
    @PrePersist void create() { var now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void updateTimestamp() { updatedAt = Instant.now(); }
    public void update(String fullName, String bio, String qualifications, int experience, String expertise, String languages, int rate, String timezone, Set<Subject> subjects) {
        this.fullName = fullName; this.professionalBio = bio; this.qualifications = qualifications; this.yearsExperience = experience;
        this.areasOfExpertise = expertise; this.languages = languages; this.hourlyRatePaise = rate; this.timezone = timezone;
        this.subjects.clear(); this.subjects.addAll(subjects);
    }
    public UUID getId() { return id; } public User getUser() { return user; } public String getFullName() { return fullName; }
    public String getAvatarUrl() { return avatarUrl; } public String getProfessionalBio() { return professionalBio; }
    void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getQualifications() { return qualifications; } public int getYearsExperience() { return yearsExperience; }
    public String getAreasOfExpertise() { return areasOfExpertise; } public String getLanguages() { return languages; }
    public int getHourlyRatePaise() { return hourlyRatePaise; } public String getTimezone() { return timezone; }
    public Set<Subject> getSubjects() { return subjects; } public Instant getCreatedAt() { return createdAt; } public Instant getUpdatedAt() { return updatedAt; }
}
