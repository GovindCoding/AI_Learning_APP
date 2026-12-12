package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.ai.LlmChatMessage;
import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.ai.LlmResponse;
import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import com.ailearning.tracker.learningservice.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class CompanionEnhancementsTest {

    private final List<LearnerMemory> memories = new ArrayList<>();
    private final List<CompanionPreference> prefs = new ArrayList<>();
    private final List<MisconceptionRecord> misconceptions = new ArrayList<>();
    private final List<RevisionItem> revisions = new ArrayList<>();
    private final List<GuidedProject> projects = new ArrayList<>();
    private final List<ProjectProgress> projectProgressList = new ArrayList<>();
    private final List<InterviewSession> interviews = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);

    private CompanionMemoryService memoryService;
    private CodePlaygroundService playgroundService;
    private LearningAgentOrchestrator orchestrator;
    private ProjectAndInterviewService projectAndInterviewService;

    @BeforeEach
    void setUp() {
        memories.clear();
        prefs.clear();
        misconceptions.clear();
        revisions.clear();
        projects.clear();
        projectProgressList.clear();
        interviews.clear();

        LearnerMemoryRepository memRepo = proxy(LearnerMemoryRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                LearnerMemory lm = (LearnerMemory) a[0];
                if (lm.getId() == null) lm.setId(seq.getAndIncrement());
                memories.removeIf(x -> x.getId().equals(lm.getId()));
                memories.add(lm);
                yield lm;
            }
            case "findById" -> memories.stream().filter(x -> x.getId().equals(a[0])).findFirst();
            case "findByUserIdOrderByUpdatedAtDesc" -> memories.stream().filter(x -> x.getUserId().equals(a[0])).toList();
            case "delete" -> {
                LearnerMemory lm = (LearnerMemory) a[0];
                memories.removeIf(x -> x.getId().equals(lm.getId()));
                yield null;
            }
            default -> List.of();
        });

        CompanionPreferenceRepository prefRepo = proxy(CompanionPreferenceRepository.class, (m, a) -> switch (m) {
            case "findByUserId" -> prefs.stream().filter(p -> p.getUserId().equals(a[0])).findFirst();
            case "save" -> {
                CompanionPreference p = (CompanionPreference) a[0];
                if (p.getId() == null) p.setId(seq.getAndIncrement());
                prefs.removeIf(x -> x.getId().equals(p.getId()));
                prefs.add(p);
                yield p;
            }
            default -> Optional.empty();
        });

        MisconceptionRecordRepository miscRepo = proxy(MisconceptionRecordRepository.class, (m, a) -> switch (m) {
            case "findByUserIdAndMisconceptionPattern" -> misconceptions.stream()
                    .filter(r -> r.getUserId().equals(a[0]) && r.getMisconceptionPattern().equals(a[1])).findFirst();
            case "findByUserIdOrderByLastSeenAtDesc" -> misconceptions.stream()
                    .filter(r -> r.getUserId().equals(a[0])).toList();
            case "findById" -> misconceptions.stream().filter(r -> r.getId().equals(a[0])).findFirst();
            case "save" -> {
                MisconceptionRecord r = (MisconceptionRecord) a[0];
                if (r.getId() == null) r.setId(seq.getAndIncrement());
                misconceptions.removeIf(x -> x.getId().equals(r.getId()));
                misconceptions.add(r);
                yield r;
            }
            default -> List.of();
        });

        RevisionItemRepository revRepo = proxy(RevisionItemRepository.class, (m, a) -> switch (m) {
            case "findByUserIdAndActiveTrueOrderByNextReviewDateAsc" -> revisions.stream()
                    .filter(r -> r.getUserId().equals(a[0]) && Boolean.TRUE.equals(r.getActive())).toList();
            case "findByUserIdAndActiveTrueAndNextReviewDateLessThanEqualOrderByNextReviewDateAsc" -> revisions.stream()
                    .filter(r -> r.getUserId().equals(a[0]) && !r.getNextReviewDate().isAfter((LocalDate) a[1])).toList();
            case "findById" -> revisions.stream().filter(r -> r.getId().equals(a[0])).findFirst();
            case "save" -> {
                RevisionItem r = (RevisionItem) a[0];
                if (r.getId() == null) r.setId(seq.getAndIncrement());
                revisions.removeIf(x -> x.getId().equals(r.getId()));
                revisions.add(r);
                yield r;
            }
            case "saveAll" -> {
                List<RevisionItem> out = new ArrayList<>();
                for (Object item : (Iterable<?>) a[0]) {
                    RevisionItem r = (RevisionItem) item;
                    if (r.getId() == null) r.setId(seq.getAndIncrement());
                    revisions.add(r);
                    out.add(r);
                }
                yield out;
            }
            default -> List.of();
        });

        LearningModuleRepository modRepo = proxy(LearningModuleRepository.class, (m, a) -> List.of(
                LearningModule.builder().id(1L).title("RAG Architecture").phaseNumber(5).active(true).sequenceOrder(1).build()
        ));

        memoryService = new CompanionMemoryService(memRepo, prefRepo, miscRepo, revRepo, modRepo);

        LlmProviderClient offlineLlm = new LlmProviderClient() {
            @Override public boolean isConfigured() { return false; }
            @Override public String resolveEffectiveProvider() { return "none"; }
            @Override public Map<String, Object> getProviderStatus() { return Map.of("configured", false); }
            @Override public LlmResponse generateCompletion(List<LlmChatMessage> messages, int maxTokens) {
                return LlmResponse.unconfigured("No provider configured");
            }
        };

        playgroundService = new CodePlaygroundService(offlineLlm, new ObjectMapper(), "", 5, 128);
        orchestrator = new LearningAgentOrchestrator();

        GuidedProjectRepository projRepo = proxy(GuidedProjectRepository.class, (m, a) -> switch (m) {
            case "count" -> (long) projects.size();
            case "save" -> {
                GuidedProject gp = (GuidedProject) a[0];
                if (gp.getId() == null) gp.setId(seq.getAndIncrement());
                projects.add(gp);
                yield gp;
            }
            case "findByActiveTrueOrderByIdAsc" -> projects;
            case "findById" -> projects.stream().filter(p -> p.getId().equals(a[0])).findFirst();
            default -> List.of();
        });
        ProjectProgressRepository ppRepo = proxy(ProjectProgressRepository.class, (m, a) -> switch (m) {
            case "findByUserIdOrderByUpdatedAtDesc" -> projectProgressList.stream().filter(p -> p.getUserId().equals(a[0])).toList();
            case "findByUserIdAndProjectId" -> projectProgressList.stream()
                    .filter(p -> p.getUserId().equals(a[0]) && p.getProject().getId().equals(a[1])).findFirst();
            case "save" -> {
                ProjectProgress pp = (ProjectProgress) a[0];
                if (pp.getId() == null) pp.setId(seq.getAndIncrement());
                projectProgressList.removeIf(x -> x.getId().equals(pp.getId()));
                projectProgressList.add(pp);
                yield pp;
            }
            default -> List.of();
        });
        InterviewSessionRepository intRepo = proxy(InterviewSessionRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                InterviewSession s = (InterviewSession) a[0];
                if (s.getId() == null) s.setId(seq.getAndIncrement());
                interviews.removeIf(x -> x.getId().equals(s.getId()));
                interviews.add(s);
                yield s;
            }
            case "findById" -> interviews.stream().filter(s -> s.getId().equals(a[0])).findFirst();
            case "findByUserIdOrderByUpdatedAtDesc" -> interviews.stream().filter(s -> s.getUserId().equals(a[0])).toList();
            default -> List.of();
        });

        projectAndInterviewService = new ProjectAndInterviewService(
                projRepo, ppRepo, intRepo,
                proxy(LearningProgressRepository.class, (m, a) -> List.of()),
                proxy(AssessmentAttemptRepository.class, (m, a) -> List.of()),
                proxy(DailyLearningTaskRepository.class, (m, a) -> List.of()),
                memoryService,
                new ObjectMapper()
        );
    }

    @Test
    void detectsMisconceptionCreatesMemoryAndUpdatesSpacedRepetition() {
        Optional<MisconceptionRecord> misc = memoryService.detectAndRecordMisconception(
                10L, "Wait, are RAG and fine-tuning the same thing?");
        assertTrue(misc.isPresent());
        assertEquals("RAG vs Fine-Tuning", misc.get().getTopic());
        assertFalse(memories.isEmpty());

        List<RevisionItem> due = memoryService.getDueRevisions(10L);
        assertFalse(due.isEmpty());
        RevisionItem reviewedOnce = memoryService.submitRevisionReview(10L, due.get(0).getId(), 5);
        assertEquals(1, reviewedOnce.getIntervalDays());
        RevisionItem reviewedTwice = memoryService.submitRevisionReview(10L, due.get(0).getId(), 5);
        assertEquals(3, reviewedTwice.getIntervalDays());

        LearnerMemory mem = memories.get(0);
        assertThrows(SecurityException.class, () -> memoryService.deleteMemory(999L, mem.getId()));
        MisconceptionRecord resolved = memoryService.resolveMisconception(10L, misc.get().getId());
        assertTrue(resolved.getResolved());
    }

    @Test
    void codePlaygroundRefusesUnsafeJvmExecutionAndDetectsCredentialLeaks() {
        Map<String, Object> res = playgroundService.analyzeOrExecute(
                "PYTHON",
                "api_key = 'sk-testsecret'\nprint('Cosine similarity: 0.99')",
                "EXECUTE",
                "Cosine similarity: 0.99",
                "Cosine similarity: 0.99"
        );
        assertEquals(false, res.get("executed"));
        assertEquals(false, res.get("sandboxConfigured"));
        @SuppressWarnings("unchecked") List<String> findings = (List<String>) res.get("staticFindings");
        assertTrue(findings.stream().anyMatch(f -> f.contains("Security warning")));
    }

    @Test
    void orchestratorUsesSingleAgentForSimpleQueryAndMultiAgentWhenNeeded() {
        LearningAgentOrchestrator.OrchestrationPlan simple = orchestrator.route(
                "What is a token?", null, "DIRECT", "BEGINNER", false, false);
        assertEquals("SINGLE_AGENT", simple.workflowMode());

        LearningAgentOrchestrator.OrchestrationPlan complex = orchestrator.route(
                "Write Java code using RAG and verify my understanding", "PRACTICAL_IMPLEMENTATION",
                "SOCRATIC", "EXPERT", true, true);
        assertEquals("MULTI_AGENT", complex.workflowMode());
        assertTrue(complex.invokedAgents().contains(LearningAgentOrchestrator.AgentRole.CODING_AGENT));
        assertTrue(complex.invokedAgents().contains(LearningAgentOrchestrator.AgentRole.RESEARCH_AGENT));
        assertTrue(complex.invokedAgents().contains(LearningAgentOrchestrator.AgentRole.REVIEWER_AGENT));
    }

    @Test
    void projectsAndMockInterviewsTrackMilestonesAndReadiness() {
        projectAndInterviewService.seedProjectsIfEmpty();
        assertEquals(6, projects.size());
        ProjectProgress prog = projectAndInterviewService.advanceMilestone(10L, projects.get(0).getId(), 0, "Step 1 done");
        assertEquals(1, prog.getCurrentMilestoneIndex());

        Map<String, Object> session = projectAndInterviewService.startInterview(10L, "LLM_RAG", "INTERMEDIATE");
        Long sessionId = (Long) session.get("id");
        Map<String, Object> afterAns = projectAndInterviewService.submitInterviewAnswer(
                10L, sessionId, "Use chunk overlap, embedding vectors, metadata filters, and delimiter citations.");
        assertTrue(((Number) afterAns.get("readinessScore")).doubleValue() >= 60.0);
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
