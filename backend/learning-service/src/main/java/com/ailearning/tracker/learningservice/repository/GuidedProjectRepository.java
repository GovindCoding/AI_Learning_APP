package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.GuidedProject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GuidedProjectRepository extends JpaRepository<GuidedProject, Long> {
    List<GuidedProject> findByActiveTrueOrderByIdAsc();
}
