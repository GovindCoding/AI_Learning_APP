package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearningModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface LearningModuleRepository extends JpaRepository<LearningModule, Long> {
    List<LearningModule> findByActiveTrueOrderBySequenceOrderAsc();
    boolean existsByTitleIgnoreCase(String title);
}
