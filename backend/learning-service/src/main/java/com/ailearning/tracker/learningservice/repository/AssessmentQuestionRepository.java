package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.AssessmentQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssessmentQuestionRepository extends JpaRepository<AssessmentQuestion, Long> {
    List<AssessmentQuestion> findByAssessmentIdAndActiveTrueAndReviewStatusOrderByIdAsc(Long assessmentId, String reviewStatus);
    List<AssessmentQuestion> findByAssessmentIdOrderByIdAsc(Long assessmentId);
}
