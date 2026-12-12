package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.CompanionAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanionAuditLogRepository extends JpaRepository<CompanionAuditLog, Long> {
    List<CompanionAuditLog> findTop100ByOrderByCreatedAtDesc();
    List<CompanionAuditLog> findByUserIdOrderByCreatedAtDesc(Long userId);
}
