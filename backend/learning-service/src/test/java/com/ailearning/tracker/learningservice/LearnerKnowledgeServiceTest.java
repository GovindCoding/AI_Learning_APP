package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.model.LearnerTopicKnowledge;
import com.ailearning.tracker.learningservice.repository.LearnerTopicKnowledgeRepository;
import com.ailearning.tracker.learningservice.service.LearnerKnowledgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class LearnerKnowledgeServiceTest {

    private final List<LearnerTopicKnowledge> nodes = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);
    private LearnerKnowledgeService service;

    @BeforeEach
    void setUp() {
        nodes.clear();

        LearnerTopicKnowledgeRepository repo = proxy(LearnerTopicKnowledgeRepository.class, (m, a) -> switch (m) {
            case "findByUserIdOrderByIdAsc" -> nodes.stream().filter(n -> n.getUserId().equals(a[0])).toList();
            case "findByUserIdAndTopicKey" -> nodes.stream()
                    .filter(n -> n.getUserId().equals(a[0]) && n.getTopicKey().equals(a[1])).findFirst();
            case "save" -> saveNode((LearnerTopicKnowledge) a[0]);
            case "saveAll" -> {
                List<LearnerTopicKnowledge> saved = new ArrayList<>();
                for (Object item : (Iterable<?>) a[0]) saved.add(saveNode((LearnerTopicKnowledge) item));
                yield saved;
            }
            default -> List.of();
        });

        service = new LearnerKnowledgeService(repo, new ObjectMapper(), 21);
    }

    private LearnerTopicKnowledge saveNode(LearnerTopicKnowledge node) {
        if (node.getId() == null) node.setId(seq.getAndIncrement());
        nodes.removeIf(x -> x.getId().equals(node.getId()));
        nodes.add(node);
        return node;
    }

    @Test
    void openingLessonDoesNotMarkUnderstoodOrMastered() {
        LearnerTopicKnowledge intro = service.recordVerifiedEvidence(
                15L, "Embeddings", "EXPOSURE_ONLY", 100.0, "Opened chat or lesson");
        assertEquals("INTRODUCED", intro.getKnowledgeState());
        assertTrue(intro.getConfidenceScore() <= 15.0);
    }

    @Test
    void verifiedEvidenceTransitionsStatesAndBlendsConfidence() {
        LearnerTopicKnowledge first = service.recordVerifiedEvidence(
                15L, "Embeddings", "CODING_EXERCISE", 82.0, "Completed vector similarity exercise");
        assertEquals("UNDERSTOOD", first.getKnowledgeState());
        assertEquals(82.0, first.getConfidenceScore());

        LearnerTopicKnowledge second = service.recordVerifiedEvidence(
                15L, "Embeddings", "ASSESSMENT", 95.0, "Scored 95% on Embeddings assessment");
        assertEquals("MASTERED", second.getKnowledgeState());
        assertTrue(second.getConfidenceScore() >= 85.0);
        assertEquals(82.0, second.getPreviousConfidenceScore());
    }

    @Test
    void enforcesPrerequisiteDependenciesAndStalenessRevision() {
        List<LearnerTopicKnowledge> unmetForRag = service.checkUnmetPrerequisites(15L, "How does RAG work?");
        assertFalse(unmetForRag.isEmpty());
        assertTrue(unmetForRag.stream().anyMatch(u -> "embeddings".equals(u.getTopicKey())));

        // Verify RAG is not marked NEXT_READY in dashboard before prerequisites are met
        Map<String, Object> dash = service.getKnowledgeDashboard(15L);
        @SuppressWarnings("unchecked") List<Map<String, Object>> recs =
                (List<Map<String, Object>>) dash.get("recommendedNextActivities");
        assertTrue(recs.stream().noneMatch(r -> "rag_retrieval".equals(r.get("topicKey"))));

        // Simulate stale mastered topic -> transitions to NEEDS_REVISION
        LearnerTopicKnowledge aiBasics = nodes.stream()
                .filter(n -> "ai_fundamentals".equals(n.getTopicKey())).findFirst().orElseThrow();
        aiBasics.setKnowledgeState("MASTERED");
        aiBasics.setConfidenceScore(92.0);
        aiBasics.setLastEvaluatedAt(LocalDateTime.now().minusDays(30));

        List<LearnerTopicKnowledge> refreshed = service.ensureInitialized(15L);
        LearnerTopicKnowledge updatedAi = refreshed.stream()
                .filter(n -> "ai_fundamentals".equals(n.getTopicKey())).findFirst().orElseThrow();
        assertEquals("NEEDS_REVISION", updatedAi.getKnowledgeState());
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
