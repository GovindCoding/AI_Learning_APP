package com.ailearning.tracker.authservice.repository;

import com.ailearning.tracker.authservice.model.LearningProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface LearningProfileRepository extends JpaRepository<LearningProfile, Long> {
    Optional<LearningProfile> findByUserId(Long userId);
}
