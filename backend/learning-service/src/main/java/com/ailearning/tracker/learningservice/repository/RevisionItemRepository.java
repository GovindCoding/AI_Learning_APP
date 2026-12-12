package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.RevisionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface RevisionItemRepository extends JpaRepository<RevisionItem, Long> {
    List<RevisionItem> findByUserIdAndActiveTrueOrderByNextReviewDateAsc(Long userId);
    List<RevisionItem> findByUserIdAndActiveTrueAndNextReviewDateLessThanEqualOrderByNextReviewDateAsc(Long userId, LocalDate date);
}
