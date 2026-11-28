package com.etutor.profile;
import com.etutor.profile.dto.SubjectResponse;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/subjects")
public class SubjectController {
    private final ProfileService profiles;
    public SubjectController(ProfileService profiles) { this.profiles = profiles; }
    @GetMapping public List<SubjectResponse> list() { return profiles.listSubjects(); }
}
