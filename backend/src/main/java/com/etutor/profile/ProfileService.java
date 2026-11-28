package com.etutor.profile;

import com.etutor.common.exception.BadRequestException;
import com.etutor.common.exception.ResourceNotFoundException;
import com.etutor.profile.dto.*;
import com.etutor.user.User;
import com.etutor.user.Role;
import com.etutor.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ProfileService {
    private static final String AVATAR_URL = "/api/v1/profiles/me/avatar";
    private final UserRepository users;
    private final SubjectRepository subjects;
    private final StudentProfileRepository students;
    private final TutorProfileRepository tutors;
    private final AvatarStorage avatars;

    public ProfileService(UserRepository users, SubjectRepository subjects, StudentProfileRepository students,
                          TutorProfileRepository tutors, AvatarStorage avatars) {
        this.users = users; this.subjects = subjects; this.students = students; this.tutors = tutors;
        this.avatars = avatars;
    }

    @Transactional
    public void uploadAvatar(UUID owner, Role role, MultipartFile file) {
        lockUser(owner);
        if (role == Role.STUDENT) {
            students.findByUserId(owner).orElseThrow(ProfileService::missingProfile).setAvatarUrl(AVATAR_URL);
        } else if (role == Role.TUTOR) {
            tutors.findByUserId(owner).orElseThrow(ProfileService::missingProfile).setAvatarUrl(AVATAR_URL);
        } else {
            throw new org.springframework.security.access.AccessDeniedException("Profile role required");
        }
        avatars.store(owner, AvatarImage.normalize(file));
    }

    public byte[] readAvatar(UUID owner) {
        return avatars.read(owner).orElseThrow(() -> new ResourceNotFoundException("No profile photo has been uploaded"));
    }

    private static ResourceNotFoundException missingProfile() {
        return new ResourceNotFoundException("Save your profile before uploading a photo");
    }

    @Transactional(readOnly = true)
    public List<SubjectResponse> listSubjects() {
        return subjects.findAllByActiveTrueOrderByNameAsc().stream().map(SubjectResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse getStudent(UUID userId) {
        return studentResponse(students.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("Student profile has not been created")));
    }

    @Transactional
    public StudentProfileResponse upsertStudent(UUID userId, StudentProfileRequest request) {
        validateTimezone(request.timezone());
        User user = lockUser(userId);
        StudentProfile profile = students.findByUserId(userId).orElseGet(() -> new StudentProfile(user));
        profile.update(clean(request.fullName()), cleanNullable(request.academicLevel()), cleanNullable(request.learningInterests()),
                cleanNullable(request.learningPreferences()), request.timezone().trim(), resolveSubjects(request.preferredSubjectIds(), false));
        return studentResponse(students.saveAndFlush(profile));
    }

    @Transactional(readOnly = true)
    public TutorProfileResponse getTutor(UUID userId) {
        return tutorResponse(tutors.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("Tutor profile has not been created")));
    }

    @Transactional
    public TutorProfileResponse upsertTutor(UUID userId, TutorProfileRequest request) {
        validateTimezone(request.timezone());
        User user = lockUser(userId);
        TutorProfile profile = tutors.findByUserId(userId).orElseGet(() -> new TutorProfile(user));
        profile.update(clean(request.fullName()), clean(request.professionalBio()), clean(request.qualifications()), request.yearsExperience(),
                cleanNullable(request.areasOfExpertise()), clean(request.languages()), request.hourlyRatePaise(), request.timezone().trim(),
                resolveSubjects(request.subjectIds(), true));
        return tutorResponse(tutors.saveAndFlush(profile));
    }

    private User lockUser(UUID id) {
        return users.findLockedById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Set<Subject> resolveSubjects(Set<UUID> ids, boolean requireOne) {
        if (ids == null || ids.isEmpty()) {
            if (requireOne) throw new BadRequestException("Select at least one subject");
            return Set.of();
        }
        List<Subject> found = subjects.findAllById(ids).stream().filter(Subject::isActive).toList();
        if (found.size() != ids.size()) throw new BadRequestException("One or more subjects are invalid or inactive");
        return new LinkedHashSet<>(found);
    }

    private static void validateTimezone(String value) {
        if (!ZoneId.getAvailableZoneIds().contains(value.trim())) {
            throw new BadRequestException("Timezone must be a valid IANA zone, such as Asia/Kolkata");
        }
    }
    private static String clean(String value) { return value.trim(); }
    private static String cleanNullable(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static List<SubjectResponse> subjectResponses(Set<Subject> values) { return values.stream().map(SubjectResponse::from).toList(); }
    private static StudentProfileResponse studentResponse(StudentProfile p) { return new StudentProfileResponse(p.getId(), p.getUser().getId(), p.getFullName(), p.getAvatarUrl(), p.getAcademicLevel(), p.getLearningInterests(), p.getLearningPreferences(), p.getTimezone(), subjectResponses(p.getPreferredSubjects()), p.getCreatedAt(), p.getUpdatedAt()); }
    private static TutorProfileResponse tutorResponse(TutorProfile p) { return new TutorProfileResponse(p.getId(), p.getUser().getId(), p.getFullName(), p.getAvatarUrl(), p.getProfessionalBio(), p.getQualifications(), p.getYearsExperience(), p.getAreasOfExpertise(), p.getLanguages(), p.getHourlyRatePaise(), p.getTimezone(), subjectResponses(p.getSubjects()), p.getCreatedAt(), p.getUpdatedAt()); }
}
