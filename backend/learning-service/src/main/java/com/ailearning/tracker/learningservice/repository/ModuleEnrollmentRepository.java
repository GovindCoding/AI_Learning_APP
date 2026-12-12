package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.ModuleEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ModuleEnrollmentRepository extends JpaRepository<ModuleEnrollment, Long> {
    List<ModuleEnrollment> findByUserId(Long userId);
    boolean existsByUserIdAndModuleId(Long userId, Long moduleId);
}
