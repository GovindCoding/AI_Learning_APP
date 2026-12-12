package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.LearnerTopicKnowledge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LearnerTopicKnowledgeRepository extends JpaRepository<LearnerTopicKnowledge, Long> {
    List<LearnerTopicKnowledge> findByUserIdOrderByIdAsc(Long userId);
    Optional<LearnerTopicKnowledge> findByUserIdAndTopicKey(Long userId, String topicKey);
}
