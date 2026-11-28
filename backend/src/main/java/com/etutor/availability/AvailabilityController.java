package com.etutor.availability;

import com.etutor.auth.security.JwtUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class AvailabilityController {
    private final AvailabilityService availability;

    AvailabilityController(AvailabilityService availability) {
        this.availability = availability;
    }

    @GetMapping("/tutor/availability")
    @PreAuthorize("hasRole('TUTOR')")
    Schedule read(@AuthenticationPrincipal JwtUserPrincipal tutor) {
        return availability.read(tutor.id());
    }

    @PutMapping("/tutor/availability")
    @PreAuthorize("hasRole('TUTOR')")
    Schedule replace(@AuthenticationPrincipal JwtUserPrincipal tutor, @Valid @RequestBody Schedule request) {
        return availability.replace(tutor.id(), request);
    }

    @GetMapping("/tutors/{id}/slots")
    AvailabilityService.Slots slots(@PathVariable UUID id, @RequestParam(required = false) LocalDate from,
                                    @RequestParam(defaultValue = "7") int days) {
        return availability.slots(id, from, days);
    }
}
