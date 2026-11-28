package com.etutor.discovery;

import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tutors")
class TutorDirectoryController {
    private final TutorDirectory directory;

    TutorDirectoryController(TutorDirectory directory) { this.directory = directory; }

    @GetMapping
    TutorDirectory.Page search(@RequestParam(defaultValue = "") String q,
                               @RequestParam(required = false) UUID subject,
                               @RequestParam(defaultValue = "") String language,
                               @RequestParam(required = false) Integer minPrice,
                               @RequestParam(required = false) Integer maxPrice,
                               @RequestParam(required = false) Integer minExperience,
                               @RequestParam(defaultValue = "NAME") TutorDirectory.Sort sort,
                               @RequestParam(required = false) String cursor,
                               @RequestParam(defaultValue = "12") int limit) {
        return directory.search(new TutorDirectory.Filters(q, subject, language, minPrice, maxPrice,
                minExperience, sort, cursor, limit));
    }

    @GetMapping("/{id}")
    TutorDirectory.Detail detail(@PathVariable UUID id) { return directory.detail(id); }
}
