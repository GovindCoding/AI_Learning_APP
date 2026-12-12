package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearningProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LearningProgressRepository extends JpaRepository<LearningProgress, Long> {
    List<LearningProgress> findByUserIdOrderByLastAccessedAtDesc(Long userId);
    Optional<LearningProgress> findByUserIdAndModuleId(Long userId, Long moduleId);
}
