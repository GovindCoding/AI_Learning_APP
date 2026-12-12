package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.InterviewSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewSessionRepository extends JpaRepository<InterviewSession, Long> {
    List<InterviewSession> findByUserIdOrderByUpdatedAtDesc(Long userId);
}
