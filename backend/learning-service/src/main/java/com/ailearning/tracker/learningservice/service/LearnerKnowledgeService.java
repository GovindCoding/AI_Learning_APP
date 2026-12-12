package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.LearnerTopicKnowledge;
import com.ailearning.tracker.learningservice.repository.LearnerTopicKnowledgeRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class LearnerKnowledgeService {

    public static final Set<String> VALID_STATES = Set.of(
            "NOT_STARTED", "INTRODUCED", "LEARNING",
            "PARTIALLY_UNDERSTOOD", "UNDERSTOOD", "MASTERED", "NEEDS_REVISION"
    );

    private static final Set<String> STRONG_EVIDENCE_TYPES = Set.of(
            "ASSESSMENT", "CODING_EXERCISE", "PRACTICAL_EXERCISE",
            "REVISION_RECALL", "SOCRATIC_VERIFIED", "PROJECT_MILESTONE"
    );

    private static final List<TopicSpec> CANONICAL_TOPICS = List.of(
            new TopicSpec("AI Fundamentals", "ai_fundamentals", "Artificial Intelligence Fundamentals", List.of()),
            new TopicSpec("AI Fundamentals", "machine_learning", "Machine Learning", List.of("ai_fundamentals")),
            new TopicSpec("AI Fundamentals", "deep_learning", "Deep Learning", List.of("ai_fundamentals", "machine_learning")),
            new TopicSpec("AI Fundamentals", "generative_ai", "Generative AI", List.of("ai_fundamentals", "machine_learning")),

            new TopicSpec("LLM Fundamentals", "tokens", "Tokens & Tokenization", List.of("generative_ai")),
            new TopicSpec("LLM Fundamentals", "embeddings", "Embeddings & Semantic Vectors", List.of("tokens")),
            new TopicSpec("LLM Fundamentals", "transformers", "Transformers & Self-Attention", List.of("deep_learning", "tokens")),
            new TopicSpec("LLM Fundamentals", "context_window", "Context Window & Inference", List.of("tokens")),
            new TopicSpec("LLM Fundamentals", "prompt_engineering", "Prompt Engineering", List.of("tokens", "context_window")),

            new TopicSpec("RAG", "document_chunking", "Document Chunking", List.of("tokens", "embeddings")),
            new TopicSpec("RAG", "vector_database", "Vector Databases", List.of("embeddings")),
            new TopicSpec("RAG", "semantic_search", "Semantic Search", List.of("embeddings", "vector_database")),
            new TopicSpec("RAG", "rag_retrieval", "Retrieval-Augmented Generation (RAG)", List.of("tokens", "embeddings", "vector_database", "semantic_search")),

            new TopicSpec("AI Agents", "function_calling", "Tools & Function Calling", List.of("prompt_engineering")),
            new TopicSpec("AI Agents", "agent_memory", "Agent Memory & Planning", List.of("function_calling", "rag_retrieval")),
            new TopicSpec("AI Agents", "multi_agent", "Multi-Agent Systems", List.of("agent_memory"))
    );

    private final LearnerTopicKnowledgeRepository knowledgeRepository;
    private final ObjectMapper objectMapper;
    private final int staleDaysThreshold;

    public LearnerKnowledgeService(
            LearnerTopicKnowledgeRepository knowledgeRepository,
            ObjectMapper objectMapper,
            @Value("${app.knowledge.stale-days:21}") int staleDaysThreshold) {
        this.knowledgeRepository = knowledgeRepository;
        this.objectMapper = objectMapper;
        this.staleDaysThreshold = Math.max(7, staleDaysThreshold);
    }

    @Transactional
    public List<LearnerTopicKnowledge> ensureInitialized(Long userId) {
        List<LearnerTopicKnowledge> existing = knowledgeRepository.findByUserIdOrderByIdAsc(userId);
        if (!existing.isEmpty()) {
            applyStalenessDecay(existing);
            return existing;
        }
        List<LearnerTopicKnowledge> seeded = new ArrayList<>();
        for (TopicSpec spec : CANONICAL_TOPICS) {
            seeded.add(LearnerTopicKnowledge.builder()
                    .userId(userId)
                    .domainName(spec.domainName())
                    .topicKey(spec.topicKey())
                    .topicTitle(spec.topicTitle())
                    .knowledgeState("NOT_STARTED")
                    .confidenceScore(0.0)
                    .previousConfidenceScore(0.0)
                    .prerequisitesJson(toJson(spec.prerequisites()))
                    .evidenceSummaryJson("[]")
                    .assessmentHistoryJson("[]")
                    .build());
        }
        return knowledgeRepository.saveAll(seeded);
    }

    /**
     * Opening a lesson or starting a chat introduces the topic without claiming understanding/mastery.
     */
    @Transactional
    public LearnerTopicKnowledge markIntroduced(Long userId, String rawTopic, String detail) {
        List<LearnerTopicKnowledge> map = ensureInitialized(userId);
        String key = resolveTopicKey(rawTopic);
        LearnerTopicKnowledge node = map.stream()
                .filter(k -> k.getTopicKey().equals(key))
                .findFirst().orElse(map.get(0));

        if ("NOT_STARTED".equalsIgnoreCase(node.getKnowledgeState())) {
            node.setKnowledgeState("INTRODUCED");
            node.setPreviousConfidenceScore(node.getConfidenceScore());
            node.setConfidenceScore(Math.max(node.getConfidenceScore(), 10.0));
            appendEvidence(node, "EXPOSURE_ONLY", 10.0, detail != null ? detail : "Topic opened for study");
            node.setUpdatedAt(LocalDateTime.now());
            return knowledgeRepository.save(node);
        }
        return node;
    }

    /**
     * Updates topic knowledge strictly from verified learning evidence (assessments, coding exercises,
     * practical projects, SM-2 recall checks, or Socratic verification).
     */
    @Transactional
    public LearnerTopicKnowledge recordVerifiedEvidence(
            Long userId,
            String rawTopic,
            String evidenceType,
            double scorePct,
            String detail) {

        String normType = evidenceType != null ? evidenceType.trim().toUpperCase() : "";
        if (!STRONG_EVIDENCE_TYPES.contains(normType)) {
            return markIntroduced(userId, rawTopic, detail);
        }

        List<LearnerTopicKnowledge> map = ensureInitialized(userId);
        String key = resolveTopicKey(rawTopic);
        LearnerTopicKnowledge node = map.stream()
                .filter(k -> k.getTopicKey().equals(key))
                .findFirst().orElse(map.get(0));

        double clampedScore = Math.max(0.0, Math.min(100.0, Math.round(scorePct * 10.0) / 10.0));
        double prevConf = node.getConfidenceScore() != null ? node.getConfidenceScore() : 0.0;

        List<Map<String, Object>> evidence = parseList(node.getEvidenceSummaryJson());
        long verifiedCountBefore = evidence.stream()
                .filter(e -> STRONG_EVIDENCE_TYPES.contains(String.valueOf(e.get("type"))))
                .count();

        double nextConf;
        if (verifiedCountBefore == 0) {
            nextConf = clampedScore;
        } else {
            nextConf = Math.round((0.65 * clampedScore + 0.35 * prevConf) * 10.0) / 10.0;
        }

        node.setPreviousConfidenceScore(prevConf);
        node.setConfidenceScore(nextConf);
        appendEvidence(node, normType, clampedScore, detail);

        if ("ASSESSMENT".equals(normType)) {
            List<Map<String, Object>> hist = parseList(node.getAssessmentHistoryJson());
            hist.add(Map.of("score", clampedScore, "evaluatedAt", LocalDateTime.now().toString()));
            if (hist.size() > 10) hist = hist.subList(hist.size() - 10, hist.size());
            node.setAssessmentHistoryJson(toJson(hist));
        }

        long totalVerifiedAfter = verifiedCountBefore + 1;
        node.setKnowledgeState(resolveStateFromConfidence(nextConf, totalVerifiedAfter));
        node.setLastEvaluatedAt(LocalDateTime.now());
        node.setUpdatedAt(LocalDateTime.now());
        return knowledgeRepository.save(node);
    }

    public List<LearnerTopicKnowledge> checkUnmetPrerequisites(Long userId, String rawTopicOrQuery) {
        List<LearnerTopicKnowledge> map = ensureInitialized(userId);
        String targetKey = resolveTopicKey(rawTopicOrQuery);
        Map<String, LearnerTopicKnowledge> byKey = new HashMap<>();
        for (LearnerTopicKnowledge item : map) byKey.put(item.getTopicKey(), item);

        LearnerTopicKnowledge target = byKey.get(targetKey);
        if (target == null) return List.of();

        List<String> prereqKeys = parseStringList(target.getPrerequisitesJson());
        List<LearnerTopicKnowledge> unmet = new ArrayList<>();
        for (String depKey : prereqKeys) {
            LearnerTopicKnowledge dep = byKey.get(depKey);
            if (dep != null && !Set.of("UNDERSTOOD", "MASTERED").contains(dep.getKnowledgeState())) {
                unmet.add(dep);
            }
        }
        return unmet;
    }

    public Map<String, Object> getKnowledgeDashboard(Long userId) {
        List<LearnerTopicKnowledge> nodes = ensureInitialized(userId);
        Map<String, LearnerTopicKnowledge> byKey = new HashMap<>();
        for (LearnerTopicKnowledge k : nodes) byKey.put(k.getTopicKey(), k);

        Map<String, Long> stateCounts = new LinkedHashMap<>();
        for (String st : VALID_STATES) stateCounts.put(st, 0L);
        double totalConfidence = 0.0;
        for (LearnerTopicKnowledge n : nodes) {
            stateCounts.put(n.getKnowledgeState(), stateCounts.getOrDefault(n.getKnowledgeState(), 0L) + 1);
            totalConfidence += n.getConfidenceScore();
        }

        // Compute prerequisite-aware recommendations
        List<Map<String, Object>> recommendations = buildAdaptiveRecommendations(nodes, byKey);

        Map<String, List<Map<String, Object>>> domains = new LinkedHashMap<>();
        for (LearnerTopicKnowledge n : nodes) {
            List<String> prereqs = parseStringList(n.getPrerequisitesJson());
            List<String> unmetTitles = prereqs.stream()
                    .map(byKey::get)
                    .filter(Objects::nonNull)
                    .filter(p -> !Set.of("UNDERSTOOD", "MASTERED").contains(p.getKnowledgeState()))
                    .map(LearnerTopicKnowledge::getTopicTitle)
                    .toList();

            Map<String, Object> card = new LinkedHashMap<>();
            card.put("id", n.getId());
            card.put("topicKey", n.getTopicKey());
            card.put("topicTitle", n.getTopicTitle());
            card.put("domainName", n.getDomainName());
            card.put("knowledgeState", n.getKnowledgeState());
            card.put("confidenceScore", n.getConfidenceScore());
            card.put("previousConfidenceScore", n.getPreviousConfidenceScore());
            card.put("prerequisites", prereqs);
            card.put("unmetPrerequisites", unmetTitles);
            card.put("readyToAdvance", unmetTitles.isEmpty());
            card.put("evidenceHistory", parseList(n.getEvidenceSummaryJson()));
            card.put("assessmentHistory", parseList(n.getAssessmentHistoryJson()));
            card.put("lastEvaluatedAt", n.getLastEvaluatedAt());

            domains.computeIfAbsent(n.getDomainName(), k -> new ArrayList<>()).add(card);
        }

        double overallCoverage = nodes.isEmpty() ? 0.0
                : Math.round((totalConfidence / nodes.size()) * 10.0) / 10.0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("disclaimer", "Confidence scores are learning estimates derived from assessments, practical coding, spaced repetition, and Socratic verification.");
        out.put("totalTopics", nodes.size());
        out.put("overallCoveragePercentage", overallCoverage);
        out.put("stateCounts", stateCounts);
        out.put("domains", domains);
        out.put("topics", nodes);
        out.put("recommendedNextActivities", recommendations);
        return out;
    }

    public String summarizeForMentorPrompt(Long userId, String query) {
        List<LearnerTopicKnowledge> nodes = ensureInitialized(userId);
        List<LearnerTopicKnowledge> unmet = checkUnmetPrerequisites(userId, query);
        String targetKey = resolveTopicKey(query);

        LearnerTopicKnowledge focus = nodes.stream()
                .filter(n -> n.getTopicKey().equals(targetKey))
                .findFirst().orElse(null);

        StringBuilder sb = new StringBuilder();
        if (focus != null) {
            sb.append("Target Concept State: ").append(focus.getTopicTitle())
                    .append(" -> ").append(focus.getKnowledgeState())
                    .append(" (Est. Confidence: ").append(focus.getConfidenceScore()).append("%)\n");
        }
        if (!unmet.isEmpty()) {
            sb.append("Prerequisite Knowledge Gaps Detected Before This Topic: ");
            sb.append(String.join(", ", unmet.stream()
                    .map(u -> u.getTopicTitle() + " [" + u.getKnowledgeState() + "]").toList()));
            sb.append(" -> Briefly bridge these prerequisite foundations before giving advanced details.\n");
        }
        List<String> known = nodes.stream()
                .filter(n -> Set.of("UNDERSTOOD", "MASTERED").contains(n.getKnowledgeState()))
                .map(n -> n.getTopicTitle() + " (" + n.getKnowledgeState() + ")")
                .limit(6).toList();
        if (!known.isEmpty()) {
            sb.append("Verified Understood/Mastered Topics: ").append(String.join(", ", known)).append("\n");
        }
        return sb.toString();
    }

    public String resolveTopicKey(String rawTopic) {
        if (rawTopic == null || rawTopic.isBlank()) return "ai_fundamentals";
        String n = rawTopic.toLowerCase();
        if (n.contains("multi-agent") || n.contains("multi agent")) return "multi_agent";
        if (n.contains("agent memory") || n.contains("planning")) return "agent_memory";
        if (n.contains("agent") || n.contains("function calling") || n.contains("tool")) return "function_calling";
        if (n.contains("rag") || n.contains("retrieval")) return "rag_retrieval";
        if (n.contains("semantic search") || n.contains("similarity")) return "semantic_search";
        if (n.contains("vector")) return "vector_database";
        if (n.contains("chunk")) return "document_chunking";
        if (n.contains("prompt")) return "prompt_engineering";
        if (n.contains("context") || n.contains("inference")) return "context_window";
        if (n.contains("transformer") || n.contains("attention")) return "transformers";
        if (n.contains("embedding")) return "embeddings";
        if (n.contains("token")) return "tokens";
        if (n.contains("deep learning") || n.contains("neural")) return "deep_learning";
        if (n.contains("generative") || n.contains("genai") || n.contains("llm")) return "generative_ai";
        if (n.contains("machine learning") || n.contains("classification")) return "machine_learning";
        return "ai_fundamentals";
    }

    private List<Map<String, Object>> buildAdaptiveRecommendations(
            List<LearnerTopicKnowledge> nodes, Map<String, LearnerTopicKnowledge> byKey) {
        List<Map<String, Object>> recs = new ArrayList<>();

        // 1. Prioritize NEEDS_REVISION & PARTIALLY_UNDERSTOOD topics
        for (LearnerTopicKnowledge n : nodes) {
            if ("NEEDS_REVISION".equals(n.getKnowledgeState()) || "PARTIALLY_UNDERSTOOD".equals(n.getKnowledgeState())) {
                recs.add(Map.of(
                        "topicKey", n.getTopicKey(),
                        "topicTitle", n.getTopicTitle(),
                        "priority", "HIGH",
                        "reason", n.getTopicTitle() + " is at " + n.getConfidenceScore() + "% (" + n.getKnowledgeState() + ").",
                        "actions", List.of(
                                "Revisit core lesson material for " + n.getTopicTitle(),
                                "Ask AI Mentor in Beginner or Socratic mode for a simpler analogy",
                                "Complete a practical exercise and retake knowledge assessment"
                        )
                ));
            }
        }

        // 2. Find NOT_STARTED / INTRODUCED / LEARNING topics whose prerequisites are ALL satisfied
        for (LearnerTopicKnowledge n : nodes) {
            if (Set.of("NOT_STARTED", "INTRODUCED", "LEARNING").contains(n.getKnowledgeState())) {
                List<String> prereqs = parseStringList(n.getPrerequisitesJson());
                boolean ready = prereqs.stream()
                        .map(byKey::get)
                        .allMatch(p -> p != null && Set.of("UNDERSTOOD", "MASTERED").contains(p.getKnowledgeState()));
                if (ready) {
                    recs.add(Map.of(
                            "topicKey", n.getTopicKey(),
                            "topicTitle", n.getTopicTitle(),
                            "priority", "NEXT_READY",
                            "reason", "All prerequisites satisfied for " + n.getTopicTitle() + ".",
                            "actions", List.of(
                                    "Study " + n.getTopicTitle() + " in Learning Modules",
                                    "Complete a coding exercise or Socratic check to raise confidence above 70%"
                            )
                    ));
                }
            }
        }
        return recs.stream().limit(5).toList();
    }

    private String resolveStateFromConfidence(double conf, long verifiedCount) {
        if (conf >= 85.0 && verifiedCount >= 2) return "MASTERED";
        if (conf >= 90.0) return "MASTERED";
        if (conf >= 70.0) return "UNDERSTOOD";
        if (conf >= 45.0) return "PARTIALLY_UNDERSTOOD";
        return "LEARNING";
    }

    private void applyStalenessDecay(List<LearnerTopicKnowledge> list) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(staleDaysThreshold);
        for (LearnerTopicKnowledge item : list) {
            if (Set.of("UNDERSTOOD", "MASTERED").contains(item.getKnowledgeState())
                    && item.getLastEvaluatedAt() != null
                    && item.getLastEvaluatedAt().isBefore(cutoff)) {
                item.setKnowledgeState("NEEDS_REVISION");
                knowledgeRepository.save(item);
            }
        }
    }

    private void appendEvidence(LearnerTopicKnowledge node, String type, double score, String detail) {
        List<Map<String, Object>> list = parseList(node.getEvidenceSummaryJson());
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", type);
        entry.put("score", score);
        entry.put("detail", detail != null ? detail : "");
        entry.put("recordedAt", LocalDateTime.now().toString());
        list.add(entry);
        if (list.size() > 12) {
            list = list.subList(list.size() - 12, list.size());
        }
        node.setEvidenceSummaryJson(toJson(list));
    }

    private List<Map<String, Object>> parseList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return new ArrayList<>(); }
    }

    private List<String> parseStringList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return List.of(); }
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception ex) { return "[]"; }
    }

    private record TopicSpec(String domainName, String topicKey, String topicTitle, List<String> prerequisites) {}
}
