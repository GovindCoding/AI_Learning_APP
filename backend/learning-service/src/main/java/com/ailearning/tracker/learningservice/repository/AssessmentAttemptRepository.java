package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.AssessmentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Long> {
    List<AssessmentAttempt> findByUserIdOrderByAttemptedAtDesc(Long userId);
    List<AssessmentAttempt> findByUserIdAndAssessmentIdOrderByAttemptedAtDesc(Long userId, Long assessmentId);
}
