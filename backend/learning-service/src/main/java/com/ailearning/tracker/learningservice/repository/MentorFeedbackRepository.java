package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.MentorFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MentorFeedbackRepository extends JpaRepository<MentorFeedback, Long> {
    List<MentorFeedback> findAllByOrderByCreatedAtDesc();
}
