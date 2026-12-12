package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.MentorConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MentorConversationRepository extends JpaRepository<MentorConversation, Long> {
    List<MentorConversation> findByUserIdOrderByUpdatedAtDesc(Long userId);
    List<MentorConversation> findByUserIdAndModuleIdOrderByUpdatedAtDesc(Long userId, Long moduleId);
}
