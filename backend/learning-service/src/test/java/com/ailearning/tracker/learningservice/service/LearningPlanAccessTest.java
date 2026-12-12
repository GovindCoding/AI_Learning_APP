package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.ModuleEnrollment;
import com.ailearning.tracker.learningservice.repository.ModuleEnrollmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LearningPlanAccessTest {

    @Test
    void freeModulesAreAccessibleWithoutEnrollment() {
        LearningPlanService service = createServiceWithEnrollments(List.of());
        LearningModule freeModule = LearningModule.builder()
                .id(1L)
                .title("Phase 1 Fundamentals")
                .accessType("FREE")
                .build();

        assertTrue(service.hasModuleAccess(10L, freeModule));
        assertTrue(service.hasModuleAccess(null, freeModule));
    }

    @Test
    void paidAndComingSoonModulesRequireEntitlement() {
        LearningPlanService service = createServiceWithEnrollments(List.of());
        LearningModule paidModule = LearningModule.builder()
                .id(6L)
                .title("Prompt Evaluation")
                .accessType("PAID")
                .build();
        LearningModule comingSoon = LearningModule.builder()
                .id(13L)
                .title("Interview Accelerator")
                .accessType("COMING_SOON")
                .build();

        assertFalse(service.hasModuleAccess(10L, paidModule));
        assertFalse(service.hasModuleAccess(10L, comingSoon));
    }

    @Test
    void enrolledUserCanAccessPaidModule() {
        ModuleEnrollment enrollment = ModuleEnrollment.builder()
                .id(1L)
                .userId(10L)
                .moduleId(6L)
                .accessTier("PAID")
                .paymentReference("pi_test_123")
                .build();
        LearningPlanService service = createServiceWithEnrollments(List.of(enrollment));

        LearningModule paidModule = LearningModule.builder()
                .id(6L)
                .title("Prompt Evaluation")
                .accessType("PAID")
                .build();
        LearningModule otherPaidModule = LearningModule.builder()
                .id(9L)
                .title("RAG Implementation")
                .accessType("PAID")
                .build();

        assertTrue(service.hasModuleAccess(10L, paidModule));
        assertFalse(service.hasModuleAccess(10L, otherPaidModule));
    }

    private LearningPlanService createServiceWithEnrollments(List<ModuleEnrollment> enrollments) {
        ModuleEnrollmentRepository repoProxy = (ModuleEnrollmentRepository) Proxy.newProxyInstance(
                ModuleEnrollmentRepository.class.getClassLoader(),
                new Class<?>[]{ModuleEnrollmentRepository.class},
                (proxy, method, args) -> {
                    if ("existsByUserIdAndModuleId".equals(method.getName())) {
                        Long uid = (Long) args[0];
                        Long mid = (Long) args[1];
                        return enrollments.stream().anyMatch(e -> uid.equals(e.getUserId()) && mid.equals(e.getModuleId()));
                    }
                    if ("findByUserId".equals(method.getName())) {
                        Long uid = (Long) args[0];
                        return enrollments.stream().filter(e -> uid.equals(e.getUserId())).toList();
                    }
                    return null;
                }
        );

        LearningPlanService service = new LearningPlanService();
        ReflectionTestUtils.setField(service, "enrollmentRepository", repoProxy);
        return service;
    }
}
