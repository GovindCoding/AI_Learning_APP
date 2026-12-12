package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.ai.LlmChatMessage;
import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.ai.LlmResponse;
import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import com.ailearning.tracker.learningservice.service.AssessmentService;
import com.ailearning.tracker.learningservice.service.AssessmentThresholdProperties;
import com.ailearning.tracker.learningservice.service.DailyTaskSchedulerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentServiceTest {

    private final List<AssessmentQuestion> questions = new ArrayList<>();
    private final List<AssessmentAttempt> attempts = new ArrayList<>();
    private final List<AssessmentResponse> responses = new ArrayList<>();
    private final List<LearningRecommendation> recommendations = new ArrayList<>();
    private final List<DailyLearningTask> revisionTasks = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);

    private Assessment assessment;
    private LearningModule mod1;
    private LearningModule mod2;
    private AssessmentService service;

    @BeforeEach
    void setUp() {
        questions.clear();
        attempts.clear();
        responses.clear();
        recommendations.clear();
        revisionTasks.clear();

        mod1 = LearningModule.builder().id(1L).phaseNumber(1).phaseName("Phase 1")
                .title("AI Fundamentals").description("Basics").category("AI")
                .difficultyLevel("ABSOLUTE_BEGINNER").accessType("FREE")
                .estimatedDuration("2h").durationHours(2.0).sequenceOrder(1).active(true).build();
        mod2 = LearningModule.builder().id(2L).phaseNumber(2).phaseName("Phase 2")
                .title("Generative AI").description("GenAI").category("GenAI")
                .difficultyLevel("BEGINNER").accessType("FREE")
                .estimatedDuration("3h").durationHours(3.0).sequenceOrder(2).active(true).build();

        assessment = Assessment.builder()
                .id(1L).module(mod1).title("AI Fundamentals Assessment")
                .passingPercentage(70).timeLimitMinutes(15).active(true).build();

        questions.add(AssessmentQuestion.builder()
                .id(10L).assessment(assessment).questionType("MCQ_SINGLE").topic("AI Basics")
                .question("What is AI?").optionsJson("[\"Smart systems\",\"HTML\",\"RAM\",\"Printer\"]")
                .correctAnswer("Smart systems").explanation("AI creates intelligent systems.")
                .reviewStatus("APPROVED").active(true).marks(1).build());
        questions.add(AssessmentQuestion.builder()
                .id(11L).assessment(assessment).questionType("TRUE_FALSE").topic("Deep Learning")
                .question("Deep learning uses neural networks.").optionsJson("[\"True\",\"False\"]")
                .correctAnswer("True").explanation("DL uses multi-layer neural networks.")
                .reviewStatus("APPROVED").active(true).marks(1).build());
        questions.add(AssessmentQuestion.builder()
                .id(12L).assessment(assessment).questionType("FILL_BLANK").topic("Terminology")
                .question("Running a trained model is called ____.").optionsJson("[]")
                .correctAnswer("inference").explanation("Inference produces predictions.")
                .reviewStatus("APPROVED").active(true).marks(1).build());
        questions.add(AssessmentQuestion.builder()
                .id(13L).assessment(assessment).questionType("MCQ_SINGLE").topic("Draft Topic")
                .question("Unreviewed AI draft?").optionsJson("[\"A\",\"B\",\"C\",\"D\"]")
                .correctAnswer("A").reviewStatus("DRAFT_AI").active(false).marks(1).build());

        AssessmentRepository assessmentRepo = proxy(AssessmentRepository.class, (m, a) -> switch (m) {
            case "findById" -> Optional.ofNullable(assessment);
            case "findByActiveTrueOrderByIdAsc" -> List.of(assessment);
            default -> List.of();
        });
        AssessmentQuestionRepository questionRepo = proxy(AssessmentQuestionRepository.class, (m, a) -> switch (m) {
            case "findByAssessmentIdAndActiveTrueAndReviewStatusOrderByIdAsc" -> questions.stream()
                    .filter(q -> Boolean.TRUE.equals(q.getActive()) && "APPROVED".equals(q.getReviewStatus()))
                    .toList();
            case "findByAssessmentIdOrderByIdAsc" -> questions;
            case "findById" -> questions.stream().filter(q -> q.getId().equals(a[0])).findFirst();
            case "save" -> a[0];
            default -> List.of();
        });
        AssessmentAttemptRepository attemptRepo = proxy(AssessmentAttemptRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                AssessmentAttempt att = (AssessmentAttempt) a[0];
                if (att.getId() == null) att.setId(seq.getAndIncrement());
                attempts.add(att);
                yield att;
            }
            case "findById" -> attempts.stream().filter(x -> x.getId().equals(a[0])).findFirst();
            case "findByUserIdOrderByAttemptedAtDesc" -> attempts.stream().filter(x -> x.getUserId().equals(a[0])).toList();
            default -> List.of();
        });
        AssessmentResponseRepository responseRepo = proxy(AssessmentResponseRepository.class, (m, a) -> switch (m) {
            case "saveAll" -> {
                for (Object item : (Iterable<?>) a[0]) responses.add((AssessmentResponse) item);
                yield responses;
            }
            case "findByAttemptIdOrderByIdAsc" -> responses;
            default -> List.of();
        });
        LearningRecommendationRepository recRepo = proxy(LearningRecommendationRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                LearningRecommendation r = (LearningRecommendation) a[0];
                if (r.getId() == null) r.setId(seq.getAndIncrement());
                recommendations.add(r);
                yield r;
            }
            case "findByUserIdOrderByCreatedAtDesc" -> recommendations;
            case "findByUserIdAndStatusOrderByCreatedAtDesc" -> recommendations;
            default -> List.of();
        });
        LearningModuleRepository moduleRepo = proxy(LearningModuleRepository.class, (m, a) -> List.of(mod1, mod2));
        LearningProgressRepository progressRepo = proxy(LearningProgressRepository.class, (m, a) -> Optional.empty());

        DailyTaskSchedulerService stubScheduler = new DailyTaskSchedulerService(null, null, null, null, null) {
            @Override
            public DailyLearningTask addAdaptiveRevisionTask(Long userId, LearningModule module, String topic, String reason) {
                DailyLearningTask t = DailyLearningTask.builder().id(seq.getAndIncrement()).userId(userId)
                        .module(module).title("Revision: " + topic).description(reason).build();
                revisionTasks.add(t);
                return t;
            }
        };

        LlmProviderClient unconfiguredLlm = new LlmProviderClient() {
            @Override public boolean isConfigured() { return false; }
            @Override public String resolveEffectiveProvider() { return "none"; }
            @Override public Map<String, Object> getProviderStatus() { return Map.of("configured", false); }
            @Override public LlmResponse generateCompletion(List<LlmChatMessage> messages, int maxTokens) {
                return LlmResponse.unconfigured("Not configured");
            }
        };

        AssessmentThresholdProperties props = new AssessmentThresholdProperties();
        service = new AssessmentService(
                assessmentRepo, questionRepo, attemptRepo, responseRepo, recRepo,
                moduleRepo, progressRepo, stubScheduler, unconfiguredLlm, props, new ObjectMapper());
    }

    @Test
    @SuppressWarnings("unchecked")
    void stripsAnswerKeysAndExcludesDraftQuestionsForLearners() {
        Map<String, Object> payload = service.getQuestionsForLearner(1L);
        List<Map<String, Object>> qs = (List<Map<String, Object>>) payload.get("questions");
        assertEquals(3, qs.size());
        for (Map<String, Object> q : qs) {
            assertFalse(q.containsKey("correctAnswer"));
            assertFalse(q.containsKey("explanation"));
            assertFalse(q.containsKey("rubric"));
        }
    }

    @Test
    void gradesDeterministicallyCreatesAdaptiveRevisionAndEnforcesOwnership() {
        Map<Long, String> answers = Map.of(
                10L, "Smart systems",
                11L, "False", // weak topic: Deep Learning
                12L, "INFERENCE"
        );
        Map<String, Object> result = service.submitAssessment(7L, 1L, answers, 42);
        assertEquals(66.7, (Double) result.get("score"));
        assertEquals("PARTIAL", result.get("band"));
        assertEquals("NEEDS_REVISION", result.get("status"));
        assertFalse(revisionTasks.isEmpty());
        assertEquals("Revision: Deep Learning", revisionTasks.get(0).getTitle());

        Long attemptId = (Long) result.get("attemptId");
        assertThrows(SecurityException.class, () -> service.getAttemptResult(999L, attemptId));
    }

    @Test
    void doesNotFabricateAiQuestionsWhenProviderUnconfigured() {
        Map<String, Object> res = service.generateAiDraftQuestions(1L, "Tokens", "BEGINNER", 3);
        assertEquals(false, res.get("providerConfigured"));
        assertEquals(0, res.get("createdCount"));
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, RepoHandler handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface},
                (proxyObj, method, args) -> handler.handle(method.getName(), args));
    }

    @FunctionalInterface
    private interface RepoHandler {
        Object handle(String methodName, Object[] args);
    }
}
