package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearningRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LearningRecommendationRepository extends JpaRepository<LearningRecommendation, Long> {
    List<LearningRecommendation> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<LearningRecommendation> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, String status);
}
