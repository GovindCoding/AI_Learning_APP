package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.CompanionPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanionPreferenceRepository extends JpaRepository<CompanionPreference, Long> {
    Optional<CompanionPreference> findByUserId(Long userId);
}
