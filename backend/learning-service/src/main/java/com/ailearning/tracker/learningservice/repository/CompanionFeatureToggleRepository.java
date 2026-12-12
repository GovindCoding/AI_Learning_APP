package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.CompanionFeatureToggle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CompanionFeatureToggleRepository extends JpaRepository<CompanionFeatureToggle, String> {
}
