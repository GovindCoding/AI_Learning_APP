package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.MentorMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MentorMessageRepository extends JpaRepository<MentorMessage, Long> {
    List<MentorMessage> findByConversationIdOrderByCreatedAtAscIdAsc(Long conversationId);
}
