package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.DailyLearningTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface DailyLearningTaskRepository extends JpaRepository<DailyLearningTask, Long> {
    List<DailyLearningTask> findByUserIdOrderByScheduledDateAscSequenceOrderAsc(Long userId);
    List<DailyLearningTask> findByUserIdAndScheduledDateOrderBySequenceOrderAsc(Long userId, LocalDate scheduledDate);
    List<DailyLearningTask> findByUserIdAndScheduledDateAfterOrderByScheduledDateAscSequenceOrderAsc(Long userId, LocalDate date);
    List<DailyLearningTask> findByUserIdAndStatusOrderByCompletedAtDesc(Long userId, String status);
    List<DailyLearningTask> findByUserIdAndScheduledDateBeforeAndStatusNot(Long userId, LocalDate date, String status);
    List<DailyLearningTask> findByUserIdAndModuleIdOrderBySequenceOrderAsc(Long userId, Long moduleId);
    void deleteByUserIdAndStatusIn(Long userId, List<String> statuses);
}
