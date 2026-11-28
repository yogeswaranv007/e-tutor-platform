package com.etutor.profile;

import com.etutor.auth.security.JwtUserPrincipal;
import com.etutor.profile.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {
    private final ProfileService profiles;
    public ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT', 'TUTOR')")
    public ResponseEntity<Void> uploadAvatar(@AuthenticationPrincipal JwtUserPrincipal principal,
                                             @RequestParam("file") MultipartFile file) {
        profiles.uploadAvatar(principal.id(), principal.role(), file);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/avatar")
    @PreAuthorize("hasAnyRole('STUDENT', 'TUTOR')")
    public ResponseEntity<byte[]> getAvatar(@AuthenticationPrincipal JwtUserPrincipal principal) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(profiles.readAvatar(principal.id()));
    }

    @GetMapping("/student/me") @PreAuthorize("hasRole('STUDENT')")
    public StudentProfileResponse getStudent(@AuthenticationPrincipal JwtUserPrincipal principal) { return profiles.getStudent(principal.id()); }
    @PutMapping("/student/me") @PreAuthorize("hasRole('STUDENT')")
    public StudentProfileResponse putStudent(@AuthenticationPrincipal JwtUserPrincipal principal, @Valid @RequestBody StudentProfileRequest request) { return profiles.upsertStudent(principal.id(), request); }
    @GetMapping("/tutor/me") @PreAuthorize("hasRole('TUTOR')")
    public TutorProfileResponse getTutor(@AuthenticationPrincipal JwtUserPrincipal principal) { return profiles.getTutor(principal.id()); }
    @PutMapping("/tutor/me") @PreAuthorize("hasRole('TUTOR')")
    public TutorProfileResponse putTutor(@AuthenticationPrincipal JwtUserPrincipal principal, @Valid @RequestBody TutorProfileRequest request) { return profiles.upsertTutor(principal.id(), request); }
}
