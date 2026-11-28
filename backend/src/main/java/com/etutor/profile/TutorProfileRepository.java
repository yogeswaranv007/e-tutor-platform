package com.etutor.profile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
public interface TutorProfileRepository extends JpaRepository<TutorProfile, UUID> { Optional<TutorProfile> findByUserId(UUID userId); }
