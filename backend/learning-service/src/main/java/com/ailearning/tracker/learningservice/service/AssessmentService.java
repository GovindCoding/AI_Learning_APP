package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.ai.LlmChatMessage;
import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.ai.LlmResponse;
import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AssessmentService {

    private final AssessmentRepository assessmentRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentResponseRepository responseRepository;
    private final LearningRecommendationRepository recommendationRepository;
    private final LearningModuleRepository moduleRepository;
    private final LearningProgressRepository progressRepository;
    private final DailyTaskSchedulerService dailyTaskSchedulerService;
    private final LlmProviderClient llmProviderClient;
    private final AssessmentThresholdProperties thresholds;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private LearnerKnowledgeService learnerKnowledgeService;

    public AssessmentService(
            AssessmentRepository assessmentRepository,
            AssessmentQuestionRepository questionRepository,
            AssessmentAttemptRepository attemptRepository,
            AssessmentResponseRepository responseRepository,
            LearningRecommendationRepository recommendationRepository,
            LearningModuleRepository moduleRepository,
            LearningProgressRepository progressRepository,
            DailyTaskSchedulerService dailyTaskSchedulerService,
            LlmProviderClient llmProviderClient,
            AssessmentThresholdProperties thresholds,
            ObjectMapper objectMapper) {
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.responseRepository = responseRepository;
        this.recommendationRepository = recommendationRepository;
        this.moduleRepository = moduleRepository;
        this.progressRepository = progressRepository;
        this.dailyTaskSchedulerService = dailyTaskSchedulerService;
        this.llmProviderClient = llmProviderClient;
        this.thresholds = thresholds;
        this.objectMapper = objectMapper;
    }

    public List<Assessment> getAllAssessments() {
        return assessmentRepository.findByActiveTrueOrderByIdAsc();
    }

    public List<Assessment> getAssessmentsForModule(Long moduleId) {
        return assessmentRepository.findByModuleIdAndActiveTrue(moduleId);
    }

    /**
     * Returns learner-facing questions WITHOUT exposing correctAnswer, rubric, or explanation before submission.
     */
    public Map<String, Object> getQuestionsForLearner(Long assessmentId) {
        Assessment assessment = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assessmentId));
        List<AssessmentQuestion> questions = questionRepository
                .findByAssessmentIdAndActiveTrueAndReviewStatusOrderByIdAsc(assessmentId, "APPROVED");

        List<Map<String, Object>> sanitized = questions.stream().map(q -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", q.getId());
            item.put("question", q.getQuestion());
            item.put("questionType", q.getQuestionType());
            item.put("options", parseOptions(q.getOptionsJson()));
            item.put("difficultyLevel", q.getDifficultyLevel());
            item.put("topic", q.getTopic());
            item.put("marks", q.getMarks());
            return item;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("assessment", assessment);
        result.put("questions", sanitized);
        result.put("thresholds", Map.of(
                "strongMin", thresholds.getStrongMin(),
                "goodMin", thresholds.getGoodMin(),
                "partialMin", thresholds.getPartialMin()
        ));
        return result;
    }

    @Transactional
    public Map<String, Object> submitAssessment(
            Long userId,
            Long assessmentId,
            Map<Long, String> submittedAnswers,
            int timeTakenSeconds) {

        Assessment assessment = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assessmentId));
        List<AssessmentQuestion> questions = questionRepository
                .findByAssessmentIdAndActiveTrueAndReviewStatusOrderByIdAsc(assessmentId, "APPROVED");
        if (questions.isEmpty()) {
            throw new IllegalStateException("No active approved questions found for this assessment.");
        }

        double totalPossibleMarks = 0.0;
        double totalObtainedMarks = 0.0;
        int correctCount = 0;

        Map<String, double[]> topicStats = new LinkedHashMap<>();
        List<AssessmentResponse> gradedResponses = new ArrayList<>();

        for (AssessmentQuestion q : questions) {
            String answer = submittedAnswers != null ? submittedAnswers.getOrDefault(q.getId(), "") : "";
            double qMarks = q.getMarks() != null && q.getMarks() > 0 ? q.getMarks() : 1.0;
            totalPossibleMarks += qMarks;

            GradeOutcome outcome = gradeQuestion(q, answer, qMarks);
            totalObtainedMarks += outcome.obtainedMarks;
            if (outcome.isCorrect) {
                correctCount++;
            }

            double[] stats = topicStats.computeIfAbsent(q.getTopic(), k -> new double[]{0.0, 0.0});
            stats[0] += outcome.obtainedMarks;
            stats[1] += qMarks;

            gradedResponses.add(AssessmentResponse.builder()
                    .question(q)
                    .submittedAnswer(answer)
                    .isCorrect(outcome.isCorrect)
                    .obtainedMarks(outcome.obtainedMarks)
                    .feedback(outcome.feedback)
                    .build());
        }

        double scorePct = totalPossibleMarks > 0
                ? Math.round((totalObtainedMarks * 100.0 / totalPossibleMarks) * 10.0) / 10.0
                : 0.0;

        String band = resolveBand(scorePct);
        String status = scorePct >= assessment.getPassingPercentage() ? "PASSED" : "NEEDS_REVISION";

        List<Map<String, Object>> topicBreakdown = new ArrayList<>();
        List<String> weakTopics = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : topicStats.entrySet()) {
            double topicPct = entry.getValue()[1] > 0
                    ? Math.round((entry.getValue()[0] * 100.0 / entry.getValue()[1]) * 10.0) / 10.0
                    : 0.0;
            String topicStatus = topicPct >= thresholds.getStrongMin() ? "Strong"
                    : (topicPct >= thresholds.getGoodMin() ? "Good" : "Needs Improvement");
            if (topicPct < thresholds.getGoodMin()) {
                weakTopics.add(entry.getKey());
            }
            if (learnerKnowledgeService != null) {
                learnerKnowledgeService.recordVerifiedEvidence(
                        userId, entry.getKey(), "ASSESSMENT", topicPct,
                        "Assessment: " + assessment.getTitle());
            }
            topicBreakdown.add(Map.of(
                    "topic", entry.getKey(),
                    "score", topicPct,
                    "status", topicStatus
            ));
        }

        LearningModule nextModule = findNextModule(assessment.getModule());
        String recommendationSummary = buildRecommendationSummary(band, weakTopics, assessment.getModule(), nextModule);

        String breakdownJson;
        try {
            breakdownJson = objectMapper.writeValueAsString(topicBreakdown);
        } catch (Exception ex) {
            breakdownJson = "[]";
        }

        AssessmentAttempt attempt = attemptRepository.save(AssessmentAttempt.builder()
                .assessment(assessment)
                .userId(userId)
                .score(scorePct)
                .totalQuestions(questions.size())
                .correctAnswers(correctCount)
                .timeTakenSeconds(Math.max(0, timeTakenSeconds))
                .status(status)
                .band(band)
                .topicBreakdownJson(breakdownJson)
                .recommendationSummary(recommendationSummary)
                .build());

        for (AssessmentResponse resp : gradedResponses) {
            resp.setAttempt(attempt);
        }
        responseRepository.saveAll(gradedResponses);

        List<LearningRecommendation> generatedRecommendations = applyAdaptivePlanAdjustments(
                userId, assessment.getModule(), nextModule, band, scorePct, weakTopics, recommendationSummary);

        syncModuleProgressOnPass(userId, assessment.getModule(), scorePct, assessment.getPassingPercentage());

        return formatAttemptResult(attempt, gradedResponses, topicBreakdown, weakTopics, nextModule, generatedRecommendations);
    }

    public Map<String, Object> getAttemptResult(Long userId, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment attempt not found: " + attemptId));
        if (!attempt.getUserId().equals(userId)) {
            throw new SecurityException("Access denied: attempt belongs to another user.");
        }
        List<AssessmentResponse> responses = responseRepository.findByAttemptIdOrderByIdAsc(attemptId);
        List<Map<String, Object>> topicBreakdown = parseTopicBreakdown(attempt.getTopicBreakdownJson());
        List<String> weakTopics = topicBreakdown.stream()
                .filter(t -> "Needs Improvement".equals(t.get("status")))
                .map(t -> String.valueOf(t.get("topic")))
                .toList();
        LearningModule nextModule = findNextModule(attempt.getAssessment().getModule());
        List<LearningRecommendation> activeRecs = recommendationRepository
                .findByUserIdAndStatusOrderByCreatedAtDesc(userId, "ACTIVE");
        return formatAttemptResult(attempt, responses, topicBreakdown, weakTopics, nextModule, activeRecs);
    }

    public List<AssessmentAttempt> getHistory(Long userId) {
        return attemptRepository.findByUserIdOrderByAttemptedAtDesc(userId);
    }

    public List<LearningRecommendation> getRecommendations(Long userId) {
        return recommendationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public LearningRecommendation updateRecommendationStatus(Long userId, Long recId, String status) {
        LearningRecommendation rec = recommendationRepository.findById(recId)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation not found: " + recId));
        if (!rec.getUserId().equals(userId)) {
            throw new SecurityException("Access denied: recommendation belongs to another user.");
        }
        rec.setStatus(status);
        return recommendationRepository.save(rec);
    }

    public List<AssessmentQuestion> getDraftQuestionsForAdmin(Long assessmentId) {
        return questionRepository.findByAssessmentIdOrderByIdAsc(assessmentId).stream()
                .filter(q -> "DRAFT_AI".equalsIgnoreCase(q.getReviewStatus()))
                .toList();
    }

    /**
     * Generates AI-assisted draft questions grounded in module content.
     * Saved as DRAFT_AI + active=false so an administrator must review and publish them before learners see them.
     */
    @Transactional
    public Map<String, Object> generateAiDraftQuestions(
            Long assessmentId, String topic, String difficulty, int count) {
        if (!llmProviderClient.isConfigured()) {
            return Map.of(
                    "providerConfigured", false,
                    "message", "No external AI provider is configured to generate draft questions. Configure AI_PROVIDER and API keys first.",
                    "createdCount", 0,
                    "drafts", List.of()
            );
        }
        Assessment assessment = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assessmentId));
        LearningModule module = assessment.getModule();
        int safeCount = Math.max(1, Math.min(5, count));

        String systemPrompt = "You are an AI curriculum author. Return ONLY a JSON array of " + safeCount
                + " unambiguous assessment questions grounded strictly in the provided module content. "
                + "Each item must have: question, questionType (MCQ_SINGLE or TRUE_FALSE or FILL_BLANK), "
                + "options (array of 4 strings for MCQ_SINGLE, [\"True\",\"False\"] for TRUE_FALSE, [] for FILL_BLANK), "
                + "correctAnswer, topic, explanation.";
        String userPrompt = "Module: " + module.getTitle()
                + "\nTarget Topic: " + (topic != null && !topic.isBlank() ? topic : module.getSubtopics())
                + "\nDifficulty: " + (difficulty != null && !difficulty.isBlank() ? difficulty : module.getDifficultyLevel())
                + "\n<<<COURSE_CONTENT>>>\n"
                + (module.getMarkdownContent() != null ? module.getMarkdownContent() : module.getDescription())
                + "\n<<<END_COURSE_CONTENT>>>";

        LlmResponse llm = llmProviderClient.generateCompletion(
                List.of(new LlmChatMessage("system", systemPrompt), new LlmChatMessage("user", userPrompt)),
                900);
        if (!llm.success()) {
            return Map.of(
                    "providerConfigured", true,
                    "message", llm.errorMessage() != null ? llm.errorMessage() : "Generation failed.",
                    "createdCount", 0,
                    "drafts", List.of()
            );
        }

        List<AssessmentQuestion> savedDrafts = parseAndValidateGeneratedQuestions(assessment, llm.content(), module.getDifficultyLevel());
        return Map.of(
                "providerConfigured", true,
                "message", "Generated " + savedDrafts.size() + " AI draft questions awaiting admin review.",
                "createdCount", savedDrafts.size(),
                "drafts", savedDrafts
        );
    }

    @Transactional
    public AssessmentQuestion publishQuestion(Long questionId, boolean approve) {
        AssessmentQuestion q = questionRepository.findById(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found: " + questionId));
        q.setReviewStatus(approve ? "APPROVED" : "REJECTED");
        q.setActive(approve);
        return questionRepository.save(q);
    }

    private List<AssessmentQuestion> parseAndValidateGeneratedQuestions(
            Assessment assessment, String rawContent, String fallbackDifficulty) {
        try {
            String cleaned = rawContent.trim();
            int start = cleaned.indexOf('[');
            int end = cleaned.lastIndexOf(']');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1);
            }
            JsonNode arr = objectMapper.readTree(cleaned);
            if (!arr.isArray()) {
                return List.of();
            }
            List<AssessmentQuestion> created = new ArrayList<>();
            for (JsonNode node : arr) {
                String questionText = node.path("question").asText("").trim();
                String type = node.path("questionType").asText("MCQ_SINGLE").trim();
                String correct = node.path("correctAnswer").asText("").trim();
                String topic = node.path("topic").asText(assessment.getModule().getTitle()).trim();
                String explanation = node.path("explanation").asText("").trim();
                List<String> options = new ArrayList<>();
                if (node.path("options").isArray()) {
                    node.path("options").forEach(o -> options.add(o.asText("")));
                }
                if (questionText.isEmpty() || correct.isEmpty()) {
                    continue;
                }
                if ("MCQ_SINGLE".equalsIgnoreCase(type) && (options.size() < 4 || !options.contains(correct))) {
                    continue;
                }
                created.add(questionRepository.save(AssessmentQuestion.builder()
                        .assessment(assessment)
                        .question(questionText)
                        .questionType(type)
                        .optionsJson(objectMapper.writeValueAsString(options))
                        .correctAnswer(correct)
                        .rubric(explanation)
                        .explanation(explanation)
                        .difficultyLevel(fallbackDifficulty != null ? fallbackDifficulty : "BEGINNER")
                        .topic(topic)
                        .marks(1)
                        .aiGenerated(true)
                        .reviewStatus("DRAFT_AI")
                        .active(false)
                        .build()));
            }
            return created;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private GradeOutcome gradeQuestion(AssessmentQuestion q, String submittedAnswer, double maxMarks) {
        String type = q.getQuestionType() != null ? q.getQuestionType().toUpperCase() : "MCQ_SINGLE";
        String submitted = submittedAnswer != null ? submittedAnswer.trim() : "";
        String expected = q.getCorrectAnswer() != null ? q.getCorrectAnswer().trim() : "";

        if (submitted.isEmpty()) {
            return new GradeOutcome(false, 0.0, "No answer submitted. " + safeExplanation(q));
        }

        switch (type) {
            case "MCQ_SINGLE", "SCENARIO", "TRUE_FALSE" -> {
                boolean match = submitted.equalsIgnoreCase(expected);
                return new GradeOutcome(match, match ? maxMarks : 0.0,
                        (match ? "Correct! " : "Incorrect. ") + safeExplanation(q));
            }
            case "MCQ_MULTI" -> {
                Set<String> expectedSet = splitNormalizedSet(expected, ",");
                Set<String> actualSet = splitNormalizedSet(submitted, submitted.contains("|") ? "\\|" : ",");
                boolean match = !expectedSet.isEmpty() && expectedSet.equals(actualSet);
                return new GradeOutcome(match, match ? maxMarks : 0.0,
                        (match ? "All required options selected. " : "Selected options did not fully match. ") + safeExplanation(q));
            }
            case "FILL_BLANK" -> {
                Set<String> variants = splitNormalizedSet(expected, "\\|");
                String normSub = submitted.toLowerCase().replaceAll("\\s+", " ").trim();
                boolean match = variants.stream().anyMatch(v -> normSub.equals(v) || normSub.contains(v));
                return new GradeOutcome(match, match ? maxMarks : 0.0,
                        (match ? "Correct! " : "Expected terminology: " + expected.replace("|", " or ") + ". ") + safeExplanation(q));
            }
            case "SHORT_ANSWER", "PRACTICAL" -> {
                return gradeSubjectiveAnswer(q, submitted, maxMarks);
            }
            default -> {
                boolean match = submitted.equalsIgnoreCase(expected);
                return new GradeOutcome(match, match ? maxMarks : 0.0, safeExplanation(q));
            }
        }
    }

    private GradeOutcome gradeSubjectiveAnswer(AssessmentQuestion q, String submitted, double maxMarks) {
        if (llmProviderClient.isConfigured()) {
            String rubric = q.getRubric() != null ? q.getRubric() : q.getExplanation();
            String system = "Grade the learner's response strictly against the rubric. Reply ONLY with JSON {\"ratio\": <0.0 to 1.0>, \"feedback\": \"<concise feedback>\"}.";
            String user = "Question: " + q.getQuestion()
                    + "\nKey Concepts: " + q.getCorrectAnswer()
                    + "\nRubric: " + rubric
                    + "\n<<<LEARNER_ANSWER>>>\n" + submitted + "\n<<<END_LEARNER_ANSWER>>>";
            LlmResponse llm = llmProviderClient.generateCompletion(
                    List.of(new LlmChatMessage("system", system), new LlmChatMessage("user", user)), 220);
            if (llm.success()) {
                try {
                    String cleaned = llm.content().trim();
                    int s = cleaned.indexOf('{');
                    int e = cleaned.lastIndexOf('}');
                    if (s >= 0 && e > s) {
                        cleaned = cleaned.substring(s, e + 1);
                    }
                    JsonNode json = objectMapper.readTree(cleaned);
                    double ratio = Math.max(0.0, Math.min(1.0, json.path("ratio").asDouble(0.0)));
                    String fb = json.path("feedback").asText(safeExplanation(q));
                    return new GradeOutcome(ratio >= 0.6, Math.round(maxMarks * ratio * 100.0) / 100.0, fb);
                } catch (Exception ignored) {
                }
            }
        }

        // Deterministic rubric keyword evaluation fallback (transparent when AI grader is absent)
        Set<String> keywords = splitNormalizedSet(q.getCorrectAnswer(), ",");
        String lower = submitted.toLowerCase();
        long matched = keywords.stream().filter(k -> !k.isBlank() && lower.contains(k)).count();
        double ratio = keywords.isEmpty()
                ? (submitted.length() >= 25 ? 1.0 : 0.5)
                : Math.min(1.0, (matched * 1.0) / Math.max(1, Math.min(3, keywords.size())));
        boolean pass = ratio >= 0.6;
        double obtained = Math.round(maxMarks * ratio * 100.0) / 100.0;
        String note = pass
                ? "Good coverage of core concepts (deterministic rubric check). "
                : "Include key ideas such as: " + q.getCorrectAnswer() + " (deterministic rubric check). ";
        return new GradeOutcome(pass, obtained, note + safeExplanation(q));
    }

    private List<LearningRecommendation> applyAdaptivePlanAdjustments(
            Long userId,
            LearningModule currentModule,
            LearningModule nextModule,
            String band,
            double scorePct,
            List<String> weakTopics,
            String summary) {

        List<LearningRecommendation> created = new ArrayList<>();
        for (String weakTopic : weakTopics) {
            String reason = "Scored below " + thresholds.getGoodMin() + "% on topic '" + weakTopic + "' (Overall: " + scorePct + "%).";
            LearningRecommendation rec = recommendationRepository.save(LearningRecommendation.builder()
                    .userId(userId)
                    .module(currentModule)
                    .topic(weakTopic)
                    .recommendationType("REVISIT".equals(band) ? "REVISIT_LESSONS" : "EXTRA_PRACTICE")
                    .reason(reason)
                    .suggestedAction("Review '" + weakTopic + "' notes and complete targeted revision task.")
                    .status("ACTIVE")
                    .build());
            created.add(rec);
            dailyTaskSchedulerService.addAdaptiveRevisionTask(userId, currentModule, weakTopic, reason);
        }

        if (("STRONG".equals(band) || "GOOD".equals(band)) && nextModule != null) {
            created.add(recommendationRepository.save(LearningRecommendation.builder()
                    .userId(userId)
                    .module(nextModule)
                    .topic(nextModule.getTitle())
                    .recommendationType("STRONG".equals(band) ? "NEXT_MODULE" : "BRIEF_REVISION")
                    .reason(summary)
                    .suggestedAction("Proceed to " + nextModule.getTitle() + " (" + nextModule.getPhaseName() + ").")
                    .status("ACTIVE")
                    .build()));
        } else if (weakTopics.isEmpty()) {
            created.add(recommendationRepository.save(LearningRecommendation.builder()
                    .userId(userId)
                    .module(currentModule)
                    .topic(currentModule.getTitle())
                    .recommendationType("PARTIAL".equals(band) ? "EXTRA_PRACTICE" : "REVISIT_LESSONS")
                    .reason(summary)
                    .suggestedAction("Practice core concepts in AI Mentor and retake assessment when ready.")
                    .status("ACTIVE")
                    .build()));
        }
        return created;
    }

    private void syncModuleProgressOnPass(Long userId, LearningModule module, double scorePct, int passingPct) {
        if (scorePct < passingPct) {
            return;
        }
        progressRepository.findByUserIdAndModuleId(userId, module.getId()).ifPresent(progress -> {
            if (!"COMPLETED".equalsIgnoreCase(progress.getStatus())) {
                progress.setProgressPercentage(Math.max(progress.getProgressPercentage(), 100));
                progress.setStatus("COMPLETED");
                progress.setCompletedAt(LocalDateTime.now());
                progress.setLastAccessedAt(LocalDateTime.now());
                progressRepository.save(progress);
            }
        });
    }

    public String resolveBand(double scorePct) {
        if (scorePct >= thresholds.getStrongMin()) return "STRONG";
        if (scorePct >= thresholds.getGoodMin()) return "GOOD";
        if (scorePct >= thresholds.getPartialMin()) return "PARTIAL";
        return "REVISIT";
    }

    private String buildRecommendationSummary(
            String band, List<String> weakTopics, LearningModule current, LearningModule next) {
        String weakNote = weakTopics.isEmpty() ? "" : " Weak topics identified: " + String.join(", ", weakTopics) + ".";
        return switch (band) {
            case "STRONG" -> "Strong mastery (" + current.getTitle() + "). Ready to advance to "
                    + (next != null ? next.getTitle() : "the next specialization") + "." + weakNote;
            case "GOOD" -> "Good understanding of " + current.getTitle()
                    + ". Brief revision recommended before advancing"
                    + (next != null ? " to " + next.getTitle() : "") + "." + weakNote;
            case "PARTIAL" -> "Partial understanding of " + current.getTitle()
                    + ". Complete the scheduled revision & extra practice exercises, then retry when ready." + weakNote;
            default -> "Foundational gaps in " + current.getTitle()
                    + ". Revisit the module reading material and ask AI Mentor for step-by-step explanations before retrying." + weakNote;
        };
    }

    private LearningModule findNextModule(LearningModule current) {
        List<LearningModule> active = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc();
        for (int i = 0; i < active.size(); i++) {
            if (active.get(i).getId().equals(current.getId()) && i + 1 < active.size()) {
                return active.get(i + 1);
            }
        }
        return null;
    }

    private Map<String, Object> formatAttemptResult(
            AssessmentAttempt attempt,
            List<AssessmentResponse> responses,
            List<Map<String, Object>> topicBreakdown,
            List<String> weakTopics,
            LearningModule nextModule,
            List<LearningRecommendation> recommendations) {
        List<Map<String, Object>> reviewItems = responses.stream().map(r -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("questionId", r.getQuestion().getId());
            item.put("question", r.getQuestion().getQuestion());
            item.put("questionType", r.getQuestion().getQuestionType());
            item.put("topic", r.getQuestion().getTopic());
            item.put("submittedAnswer", r.getSubmittedAnswer());
            item.put("correctAnswer", r.getQuestion().getCorrectAnswer());
            item.put("isCorrect", r.getIsCorrect());
            item.put("obtainedMarks", r.getObtainedMarks());
            item.put("maxMarks", r.getQuestion().getMarks());
            item.put("explanation", r.getQuestion().getExplanation());
            item.put("feedback", r.getFeedback());
            return item;
        }).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("attemptId", attempt.getId());
        out.put("assessmentId", attempt.getAssessment().getId());
        out.put("assessmentTitle", attempt.getAssessment().getTitle());
        out.put("moduleId", attempt.getAssessment().getModule().getId());
        out.put("moduleTitle", attempt.getAssessment().getModule().getTitle());
        out.put("score", attempt.getScore());
        out.put("totalQuestions", attempt.getTotalQuestions());
        out.put("correctAnswers", attempt.getCorrectAnswers());
        out.put("incorrectAnswers", Math.max(0, attempt.getTotalQuestions() - attempt.getCorrectAnswers()));
        out.put("timeTakenSeconds", attempt.getTimeTakenSeconds());
        out.put("status", attempt.getStatus());
        out.put("band", attempt.getBand());
        out.put("topicBreakdown", topicBreakdown);
        out.put("weakTopics", weakTopics);
        out.put("recommendationSummary", attempt.getRecommendationSummary());
        out.put("nextRecommendedModule", nextModule);
        out.put("recommendations", recommendations);
        out.put("questionReviews", reviewItems);
        out.put("attemptedAt", attempt.getAttemptedAt());
        return out;
    }

    private List<String> parseOptions(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(optionsJson, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<Map<String, Object>> parseTopicBreakdown(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Set<String> splitNormalizedSet(String raw, String regexDelimiter) {
        if (raw == null || raw.isBlank()) return Set.of();
        return Arrays.stream(raw.split(regexDelimiter))
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private String safeExplanation(AssessmentQuestion q) {
        return q.getExplanation() != null ? q.getExplanation() : "";
    }

    private record GradeOutcome(boolean isCorrect, double obtainedMarks, String feedback) {}
}
