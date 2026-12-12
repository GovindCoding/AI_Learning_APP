package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.AssessmentResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssessmentResponseRepository extends JpaRepository<AssessmentResponse, Long> {
    List<AssessmentResponse> findByAttemptIdOrderByIdAsc(Long attemptId);
}
