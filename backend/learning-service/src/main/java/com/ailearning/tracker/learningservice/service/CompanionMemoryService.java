package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CompanionMemoryService {

    private final LearnerMemoryRepository memoryRepository;
    private final CompanionPreferenceRepository preferenceRepository;
    private final MisconceptionRecordRepository misconceptionRepository;
    private final RevisionItemRepository revisionRepository;
    private final LearningModuleRepository moduleRepository;

    @Autowired(required = false)
    private LearnerKnowledgeService learnerKnowledgeService;

    public CompanionMemoryService(
            LearnerMemoryRepository memoryRepository,
            CompanionPreferenceRepository preferenceRepository,
            MisconceptionRecordRepository misconceptionRepository,
            RevisionItemRepository revisionRepository,
            LearningModuleRepository moduleRepository) {
        this.memoryRepository = memoryRepository;
        this.preferenceRepository = preferenceRepository;
        this.misconceptionRepository = misconceptionRepository;
        this.revisionRepository = revisionRepository;
        this.moduleRepository = moduleRepository;
    }

    // ---------- Companion Preferences ----------

    public CompanionPreference getOrCreatePreference(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .orElseGet(() -> preferenceRepository.save(CompanionPreference.builder()
                        .userId(userId)
                        .interactionMode("DIRECT")
                        .teachingMode("BEGINNER")
                        .preferredLanguage("EN")
                        .defaultCodingLanguage("Python")
                        .revisionRemindersEnabled(true)
                        .voiceAutoSpeak(false)
                        .playbackSpeed(1.0)
                        .build()));
    }

    @Transactional
    public CompanionPreference updatePreference(Long userId, Map<String, Object> payload) {
        CompanionPreference pref = getOrCreatePreference(userId);
        if (payload.get("interactionMode") != null) {
            pref.setInteractionMode(validateEnum(payload.get("interactionMode").toString(),
                    Set.of("DIRECT", "SOCRATIC", "GUIDED", "PRACTICE"), pref.getInteractionMode()));
        }
        if (payload.get("teachingMode") != null) {
            pref.setTeachingMode(validateEnum(payload.get("teachingMode").toString(),
                    Set.of("BEGINNER", "DETAILED", "PRACTICAL", "INTERVIEW", "EXPERT"), pref.getTeachingMode()));
        }
        if (payload.get("preferredLanguage") != null) {
            pref.setPreferredLanguage(validateEnum(payload.get("preferredLanguage").toString(),
                    Set.of("EN", "HI", "MR"), pref.getPreferredLanguage()));
        }
        if (payload.get("defaultCodingLanguage") != null) {
            pref.setDefaultCodingLanguage(payload.get("defaultCodingLanguage").toString());
        }
        if (payload.get("revisionRemindersEnabled") != null) {
            pref.setRevisionRemindersEnabled(Boolean.parseBoolean(payload.get("revisionRemindersEnabled").toString()));
        }
        if (payload.get("voiceAutoSpeak") != null) {
            pref.setVoiceAutoSpeak(Boolean.parseBoolean(payload.get("voiceAutoSpeak").toString()));
        }
        if (payload.get("playbackSpeed") != null) {
            double speed = Double.parseDouble(payload.get("playbackSpeed").toString());
            pref.setPlaybackSpeed(Math.max(0.5, Math.min(2.0, speed)));
        }
        pref.setUpdatedAt(LocalDateTime.now());
        return preferenceRepository.save(pref);
    }

    // ---------- Personalized Learning Memory (CRUD) ----------

    public List<LearnerMemory> listMemories(Long userId) {
        return memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    @Transactional
    public LearnerMemory addMemory(Long userId, String memoryType, String topic, String content, String confidence, String source) {
        String safeType = validateEnum(memoryType,
                Set.of("LEARNED_TOPIC", "STRUGGLE_TOPIC", "FAQ", "PREFERENCE", "MISCONCEPTION", "GOAL"), "LEARNED_TOPIC");
        return memoryRepository.save(LearnerMemory.builder()
                .userId(userId)
                .memoryType(safeType)
                .topic(topic != null && !topic.isBlank() ? topic.trim() : "General AI")
                .content(content != null ? content.trim() : "")
                .confidenceLevel(confidence != null ? confidence.toUpperCase() : "MEDIUM")
                .source(source != null ? source.toUpperCase() : "USER")
                .updatedAt(LocalDateTime.now())
                .build());
    }

    @Transactional
    public LearnerMemory updateMemory(Long userId, Long memoryId, String topic, String content, String confidence, String memoryType) {
        LearnerMemory mem = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new IllegalArgumentException("Memory not found: " + memoryId));
        if (!mem.getUserId().equals(userId)) {
            throw new SecurityException("Access denied: memory belongs to another user.");
        }
        if (topic != null && !topic.isBlank()) mem.setTopic(topic.trim());
        if (content != null && !content.isBlank()) mem.setContent(content.trim());
        if (confidence != null && !confidence.isBlank()) mem.setConfidenceLevel(confidence.toUpperCase());
        if (memoryType != null && !memoryType.isBlank()) {
            mem.setMemoryType(validateEnum(memoryType,
                    Set.of("LEARNED_TOPIC", "STRUGGLE_TOPIC", "FAQ", "PREFERENCE", "MISCONCEPTION", "GOAL"), mem.getMemoryType()));
        }
        mem.setUpdatedAt(LocalDateTime.now());
        return memoryRepository.save(mem);
    }

    @Transactional
    public void deleteMemory(Long userId, Long memoryId) {
        LearnerMemory mem = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new IllegalArgumentException("Memory not found: " + memoryId));
        if (!mem.getUserId().equals(userId)) {
            throw new SecurityException("Access denied: memory belongs to another user.");
        }
        memoryRepository.delete(mem);
    }

    @Transactional
    public int clearAllMemories(Long userId) {
        List<LearnerMemory> items = memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        int count = items.size();
        for (LearnerMemory m : items) {
            memoryRepository.delete(m);
        }
        return count;
    }

    @Transactional
    public void captureInteractionMemory(Long userId, LearningModule module, String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) return;
        String topic = module != null ? module.getTitle() : "AI Concepts";
        List<LearnerMemory> existing = memoryRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        boolean recentSame = existing.stream().limit(5)
                .anyMatch(m -> topic.equalsIgnoreCase(m.getTopic()) && "FAQ".equalsIgnoreCase(m.getMemoryType()));
        if (!recentSame) {
            String summary = userPrompt.length() > 140 ? userPrompt.substring(0, 137) + "..." : userPrompt;
            addMemory(userId, "FAQ", topic, "Asked: " + summary, "MEDIUM", "MENTOR");
        }
    }

    // ---------- Misconception Detection ----------

    public List<MisconceptionRecord> listMisconceptions(Long userId) {
        return misconceptionRepository.findByUserIdOrderByLastSeenAtDesc(userId);
    }

    @Transactional
    public Optional<MisconceptionRecord> detectAndRecordMisconception(Long userId, String learnerText) {
        if (learnerText == null || learnerText.isBlank()) {
            return Optional.empty();
        }
        String norm = learnerText.toLowerCase();
        MisconceptionRule matched = matchMisconceptionRule(norm);
        if (matched == null) {
            return Optional.empty();
        }

        MisconceptionRecord record = misconceptionRepository
                .findByUserIdAndMisconceptionPattern(userId, matched.patternKey)
                .map(existing -> {
                    existing.setOccurrenceCount(existing.getOccurrenceCount() + 1);
                    existing.setResolved(false);
                    existing.setLastSeenAt(LocalDateTime.now());
                    return misconceptionRepository.save(existing);
                })
                .orElseGet(() -> {
                    Long recModId = findMatchingModuleId(matched.topicKeyword);
                    return misconceptionRepository.save(MisconceptionRecord.builder()
                            .userId(userId)
                            .topic(matched.topic)
                            .misconceptionPattern(matched.patternKey)
                            .clarification(matched.clarification)
                            .contrastingExample(matched.contrastingExample)
                            .recommendedModuleId(recModId)
                            .occurrenceCount(1)
                            .resolved(false)
                            .build());
                });

        // Record non-stigmatizing memory & schedule a spaced-repetition recall card
        addMemory(userId, "MISCONCEPTION", matched.topic,
                matched.clarification + " Contrasting example: " + matched.contrastingExample,
                "LOW", "MENTOR");
        createRevisionCardIfAbsent(userId, record.getRecommendedModuleId(), matched.topic,
                "Clarify misconception: " + matched.clarificationQuestion, matched.clarification);

        return Optional.of(record);
    }

    @Transactional
    public MisconceptionRecord resolveMisconception(Long userId, Long misconceptionId) {
        MisconceptionRecord rec = misconceptionRepository.findById(misconceptionId)
                .orElseThrow(() -> new IllegalArgumentException("Misconception record not found: " + misconceptionId));
        if (!rec.getUserId().equals(userId)) {
            throw new SecurityException("Access denied.");
        }
        rec.setResolved(true);
        rec.setLastSeenAt(LocalDateTime.now());
        MisconceptionRecord saved = misconceptionRepository.save(rec);
        if (learnerKnowledgeService != null) {
            learnerKnowledgeService.recordVerifiedEvidence(userId, saved.getTopic(), "SOCRATIC_VERIFIED", 72.0,
                    "Resolved misconception: " + saved.getTopic());
        }
        return saved;
    }

    // ---------- Smart Revision & Spaced Repetition (SM-2) ----------

    @Transactional
    public List<RevisionItem> getOrSeedRevisionItems(Long userId) {
        List<RevisionItem> all = revisionRepository.findByUserIdAndActiveTrueOrderByNextReviewDateAsc(userId);
        if (all.isEmpty()) {
            all = seedBaselineFlashcards(userId);
        }
        return all;
    }

    @Transactional
    public List<RevisionItem> getDueRevisions(Long userId) {
        getOrSeedRevisionItems(userId);
        return revisionRepository
                .findByUserIdAndActiveTrueAndNextReviewDateLessThanEqualOrderByNextReviewDateAsc(userId, LocalDate.now());
    }

    @Transactional
    public RevisionItem submitRevisionReview(Long userId, Long itemId, int qualityScore) {
        RevisionItem item = revisionRepository.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Revision item not found: " + itemId));
        if (!item.getUserId().equals(userId)) {
            throw new SecurityException("Access denied.");
        }
        int q = Math.max(0, Math.min(5, qualityScore));
        item.setLastQualityScore(q);

        // SM-2 Spaced Repetition interval calculation
        if (q < 3) {
            item.setRepetitions(0);
            item.setIntervalDays(1);
        } else {
            int reps = item.getRepetitions() + 1;
            int nextInterval = switch (reps) {
                case 1 -> 1;
                case 2 -> 3;
                default -> (int) Math.round(item.getIntervalDays() * item.getEaseFactor());
            };
            double nextEase = item.getEaseFactor() + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02));
            item.setEaseFactor(Math.max(1.3, Math.round(nextEase * 100.0) / 100.0));
            item.setRepetitions(reps);
            item.setIntervalDays(nextInterval);
        }
        item.setNextReviewDate(LocalDate.now().plusDays(item.getIntervalDays()));
        RevisionItem saved = revisionRepository.save(item);
        if (learnerKnowledgeService != null) {
            learnerKnowledgeService.recordVerifiedEvidence(userId, saved.getTopic(), "REVISION_RECALL", q * 20.0,
                    "SM-2 Recall Review (quality=" + q + "/5)");
        }
        return saved;
    }

    @Transactional
    public RevisionItem createRevisionCardIfAbsent(Long userId, Long moduleId, String topic, String front, String back) {
        List<RevisionItem> existing = revisionRepository.findByUserIdAndActiveTrueOrderByNextReviewDateAsc(userId);
        for (RevisionItem item : existing) {
            if (item.getQuestionFront().equalsIgnoreCase(front)) {
                return item;
            }
        }
        return revisionRepository.save(RevisionItem.builder()
                .userId(userId)
                .moduleId(moduleId)
                .topic(topic)
                .questionFront(front)
                .answerBack(back)
                .nextReviewDate(LocalDate.now())
                .build());
    }

    public Map<String, Object> getWeeklyRevisionSummary(Long userId) {
        List<RevisionItem> all = getOrSeedRevisionItems(userId);
        long dueToday = all.stream().filter(r -> !r.getNextReviewDate().isAfter(LocalDate.now())).count();
        long mastered = all.stream().filter(r -> r.getRepetitions() >= 2 && r.getLastQualityScore() >= 4).count();
        CompanionPreference pref = getOrCreatePreference(userId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCards", all.size());
        out.put("dueTodayCount", dueToday);
        out.put("masteredCardsCount", mastered);
        out.put("remindersEnabled", pref.getRevisionRemindersEnabled());
        out.put("dueItems", all.stream().filter(r -> !r.getNextReviewDate().isAfter(LocalDate.now())).toList());
        out.put("upcomingItems", all);
        return out;
    }

    private List<RevisionItem> seedBaselineFlashcards(Long userId) {
        List<RevisionItem> defaults = List.of(
                RevisionItem.builder().userId(userId).topic("AI vs ML")
                        .questionFront("How is Machine Learning different from traditional rule-based programming and general AI?")
                        .answerBack("AI is the broad discipline of intelligent behavior; Machine Learning is the subset where models learn patterns from data instead of hardcoded rules.")
                        .nextReviewDate(LocalDate.now()).build(),
                RevisionItem.builder().userId(userId).topic("Training vs Inference")
                        .questionFront("Contrast Training vs. Inference in an LLM lifecycle.")
                        .answerBack("Training learns model weights across huge datasets; Inference runs the frozen model on new user prompts to generate tokens.")
                        .nextReviewDate(LocalDate.now()).build(),
                RevisionItem.builder().userId(userId).topic("RAG vs Fine-Tuning")
                        .questionFront("When should you choose RAG instead of fine-tuning an LLM?")
                        .answerBack("Choose RAG when you need accurate answers over live, changing, or private documents with citations; choose fine-tuning to shape behavior or domain style.")
                        .nextReviewDate(LocalDate.now()).build(),
                RevisionItem.builder().userId(userId).topic("Embeddings")
                        .questionFront("Why do Embeddings outperform exact keyword search for semantic retrieval?")
                        .answerBack("Embeddings encode meaning as dense numeric vectors so synonyms and paraphrases remain close in vector space.")
                        .nextReviewDate(LocalDate.now().plusDays(1)).build()
        );
        return revisionRepository.saveAll(defaults);
    }

    private MisconceptionRule matchMisconceptionRule(String norm) {
        if ((norm.contains("rag") && norm.contains("retrain"))
                || (norm.contains("rag") && norm.contains("fine-tun") && norm.contains("same"))) {
            return new MisconceptionRule("RAG vs Fine-Tuning", "CONFUSING_RAG_AND_FINETUNING", "RAG",
                    "RAG retrieves external documents at query time without modifying model weights; fine-tuning updates weights during training.",
                    "Think of RAG as giving an open-book reference sheet during an exam vs. fine-tuning as months of specialized study.",
                    "What is the key difference between RAG and Fine-Tuning?");
        }
        if ((norm.contains("training") && norm.contains("inference") && (norm.contains("same") || norm.contains("always trains")))
                || (norm.contains("chatgpt learns from every prompt") || norm.contains("inference updates weights"))) {
            return new MisconceptionRule("Training vs Inference", "CONFUSING_TRAINING_AND_INFERENCE", "LLM",
                    "Standard inference uses fixed trained model weights inside the context window and does not permanently retrain the model weights on your single prompt.",
                    "Training builds the engine in a factory; inference is driving the car.",
                    "Does inference modify neural network weights?");
        }
        if (norm.contains("ai and ml are the exact same") || norm.contains("ai is only chatgpt")) {
            return new MisconceptionRule("AI vs Machine Learning", "CONFUSING_AI_AND_ML", "Fundamentals",
                    "AI is the umbrella field of intelligent systems (including search, rules, ML, GenAI); Machine Learning learns from data, and LLMs are one generative family.",
                    "Search engines, chess solvers, spam filters, and chatbots are different branches under the AI umbrella.",
                    "Give one example of AI that is not an LLM chatbot.");
        }
        if (norm.contains("embedding") && (norm.contains("encrypt") || norm.contains("only exact keyword"))) {
            return new MisconceptionRule("Embeddings", "MISUNDERSTANDING_EMBEDDINGS", "Embedding",
                    "Embeddings are reversible-free semantic feature vectors representing meaning, NOT encryption and NOT exact-string matching.",
                    "'Car' and 'Automobile' share high cosine similarity despite sharing zero letters.",
                    "Why do 'automobile' and 'car' score close in embedding space?");
        }
        if (norm.contains("agent") && norm.contains("no tools")) {
            return new MisconceptionRule("AI Agents", "MISUNDERSTANDING_AGENTS", "Agent",
                    "AI Agents combine LLM reasoning with planning, memory, and validated tool/function calls in a feedback loop.",
                    "A plain chatbot answers once from memory; an agent checks a database, runs a calculation, verifies the result, and then responds.",
                    "What loop turns a single LLM call into an AI Agent?");
        }
        return null;
    }

    private Long findMatchingModuleId(String keyword) {
        if (moduleRepository == null) return null;
        return moduleRepository.findByActiveTrueOrderBySequenceOrderAsc().stream()
                .filter(m -> m.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .map(LearningModule::getId)
                .findFirst().orElse(null);
    }

    private String validateEnum(String raw, Set<String> allowed, String fallback) {
        if (raw == null) return fallback;
        String upper = raw.trim().toUpperCase();
        return allowed.contains(upper) ? upper : fallback;
    }

    private record MisconceptionRule(
            String topic,
            String patternKey,
            String topicKeyword,
            String clarification,
            String contrastingExample,
            String clarificationQuestion
    ) {}
}
