package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearnerMemory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LearnerMemoryRepository extends JpaRepository<LearnerMemory, Long> {
    List<LearnerMemory> findByUserIdOrderByUpdatedAtDesc(Long userId);
    List<LearnerMemory> findByUserIdAndMemoryTypeOrderByUpdatedAtDesc(Long userId, String memoryType);
}
