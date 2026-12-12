package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.MisconceptionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MisconceptionRecordRepository extends JpaRepository<MisconceptionRecord, Long> {
    List<MisconceptionRecord> findByUserIdOrderByLastSeenAtDesc(Long userId);
    Optional<MisconceptionRecord> findByUserIdAndMisconceptionPattern(Long userId, String pattern);
}
