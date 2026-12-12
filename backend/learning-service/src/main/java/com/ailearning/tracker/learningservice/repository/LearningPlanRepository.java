package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearningPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LearningPlanRepository extends JpaRepository<LearningPlan, Long> {
    Optional<LearningPlan> findTopByUserIdOrderByCreatedAtDesc(Long userId);
    List<LearningPlan> findByUserIdOrderByCreatedAtDesc(Long userId);
}
