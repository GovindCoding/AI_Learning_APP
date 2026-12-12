package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.ProjectProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectProgressRepository extends JpaRepository<ProjectProgress, Long> {
    List<ProjectProgress> findByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<ProjectProgress> findByUserIdAndProjectId(Long userId, Long projectId);
}
