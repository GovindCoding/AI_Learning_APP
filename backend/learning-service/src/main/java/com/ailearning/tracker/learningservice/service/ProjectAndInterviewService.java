package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Order(4)
public class ProjectAndInterviewService implements CommandLineRunner {

    private final GuidedProjectRepository projectRepository;
    private final ProjectProgressRepository projectProgressRepository;
    private final InterviewSessionRepository interviewRepository;
    private final LearningProgressRepository learningProgressRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final DailyLearningTaskRepository dailyTaskRepository;
    private final CompanionMemoryService companionMemoryService;
    private final ObjectMapper objectMapper;

    public ProjectAndInterviewService(
            GuidedProjectRepository projectRepository,
            ProjectProgressRepository projectProgressRepository,
            InterviewSessionRepository interviewRepository,
            LearningProgressRepository learningProgressRepository,
            AssessmentAttemptRepository assessmentAttemptRepository,
            DailyLearningTaskRepository dailyTaskRepository,
            CompanionMemoryService companionMemoryService,
            ObjectMapper objectMapper) {
        this.projectRepository = projectRepository;
        this.projectProgressRepository = projectProgressRepository;
        this.interviewRepository = interviewRepository;
        this.learningProgressRepository = learningProgressRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
        this.dailyTaskRepository = dailyTaskRepository;
        this.companionMemoryService = companionMemoryService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) {
        seedProjectsIfEmpty();
    }

    @Transactional
    public void seedProjectsIfEmpty() {
        if (projectRepository.count() > 0) return;
        saveProject("basic-chatbot", "Build a Basic AI Chatbot", "BEGINNER", "Python, HTTP Client, Prompt Templates",
                "Understand conversation state, system instructions, and clean API error handling.",
                "Phase 1 & Phase 2 AI Fundamentals",
                "Frontend chat UI -> Backend REST API -> Conversation History DB -> LLM Adapter",
                List.of(
                        "Milestone 1: Define system persona & safe prompt wrapper",
                        "Milestone 2: Store user & assistant turns with timestamps",
                        "Milestone 3: Handle timeouts, rate limits, and missing API key errors",
                        "Milestone 4: Test multi-turn memory continuity"
                ),
                "Verify empty messages fail validation and unconfigured keys return helpful setup errors.",
                "Clean separation of frontend UI from server-side API credentials.");

        saveProject("llm-app", "Build an LLM-Powered Summarizer & Tutor App", "BEGINNER", "Java 21, Spring Boot, Angular, Structured JSON",
                "Integrate structured prompt engineering and schema validation for predictable outputs.",
                "Phase 3 Prompt Engineering",
                "Client Request -> Schema-Constrained Prompt -> JSON Parser & Validator -> UI Renderer",
                List.of(
                        "Milestone 1: Create few-shot JSON schema prompt",
                        "Milestone 2: Validate output JSON fields defensively",
                        "Milestone 3: Add retry & token usage logging"
                ),
                "Test edge cases like malformed JSON or long inputs.",
                "Reliable JSON extraction and graceful fallback handling.");

        saveProject("rag-application", "Create a RAG Knowledge Assistant", "INTERMEDIATE", "Spring Boot, Embeddings, Chunking, Vector Search",
                "Ground AI answers in approved Markdown/PDF/DOCX documents with section citations.",
                "Phase 5 LLM Application Development",
                "Document Ingestion -> Chunking & Overlap -> Embeddings Index -> Top-K Retrieval -> Grounded Answer",
                List.of(
                        "Milestone 1: Extract & chunk text with heading metadata",
                        "Milestone 2: Compute embeddings & cosine similarity search",
                        "Milestone 3: Wrap retrieved chunks in anti-injection delimiters",
                        "Milestone 4: Display exact document & section citations"
                ),
                "Ask questions outside the knowledge base and confirm clear separation from general knowledge.",
                "Zero fabricated citations and accurate top-k recall.");

        saveProject("spring-ollama", "Integrate Ollama with Java Spring Boot", "INTERMEDIATE", "Java 21, Spring Boot 3, HttpClient, Ollama",
                "Run private local LLMs via Ollama /api/chat without sending sensitive data off-machine.",
                "Phase 4 AI Development Tools",
                "Spring Boot Service -> java.net.http.HttpClient -> Local Ollama REST API (11434)",
                List.of(
                        "Milestone 1: Externalize OLLAMA_BASE_URL & model name in application.yml",
                        "Milestone 2: Implement non-streaming /api/chat DTO & parser",
                        "Milestone 3: Add connection timeout and offline diagnostic message"
                ),
                "Test when Ollama server is stopped to confirm resilient timeout messaging.",
                "100% local inference with externalized configuration.");

        saveProject("ai-agent", "Build a Tool-Calling AI Agent", "INTERMEDIATE", "Java / Python, Function Calling, Guardrails, Memory",
                "Design a Reason -> Act (Tool) -> Observe -> Verify agent loop with safety boundaries.",
                "Phase 6 AI Agents",
                "Goal -> Planner -> Schema-Validated Tool Registry -> Iteration Guard -> Final Answer",
                List.of(
                        "Milestone 1: Define strict tool schemas with allowlisted actions",
                        "Milestone 2: Implement max-iteration cap to stop infinite loops",
                        "Milestone 3: Log each tool observation for auditability"
                ),
                "Verify invalid tool parameters are rejected before execution.",
                "Safe bounded agent execution with transparent trace.");

        saveProject("multi-agent", "Develop a Multi-Agent Application", "ADVANCED", "Orchestrator, Specialized Agents, Reviewer Agent",
                "Coordinate Research, Coding, Assessment, and Reviewer agents selectively only when needed.",
                "Phase 6 Multi-Agent Systems",
                "Intent Router -> Simple Single-Agent Fast Path OR Coordinated Multi-Agent Pipeline -> Reviewer",
                List.of(
                        "Milestone 1: Build intent router distinguishing simple vs. complex queries",
                        "Milestone 2: Share normalized learner context cleanly across agents",
                        "Milestone 3: Engage Reviewer Agent to verify citations and safety"
                ),
                "Confirm simple queries use single agent while complex workflows record multi-agent trace.",
                "Measurable coordination without wasteful redundant LLM calls.");
    }

    private void saveProject(
            String slug, String title, String difficulty, String stack, String objectives,
            String prereq, String arch, List<String> milestones, String testing, String eval) {
        try {
            projectRepository.save(GuidedProject.builder()
                    .slug(slug).title(title).difficulty(difficulty).techStack(stack)
                    .objectives(objectives).prerequisites(prereq).architectureSummary(arch)
                    .milestonesJson(objectMapper.writeValueAsString(milestones))
                    .testingInstructions(testing).evaluationCriteria(eval).active(true).build());
        } catch (Exception ignored) {}
    }

    public List<Map<String, Object>> listProjectsWithProgress(Long userId) {
        List<GuidedProject> projects = projectRepository.findByActiveTrueOrderByIdAsc();
        Map<Long, ProjectProgress> byProjectId = new HashMap<>();
        for (ProjectProgress pp : projectProgressRepository.findByUserIdOrderByUpdatedAtDesc(userId)) {
            byProjectId.put(pp.getProject().getId(), pp);
        }
        return projects.stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("project", p);
            m.put("milestones", parseStringList(p.getMilestonesJson()));
            m.put("progress", byProjectId.get(p.getId()));
            return m;
        }).toList();
    }

    @Transactional
    public ProjectProgress advanceMilestone(Long userId, Long projectId, int milestoneIndex, String notes) {
        GuidedProject project = projectRepository.findById(projectId)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + projectId));
        List<String> milestones = parseStringList(project.getMilestonesJson());

        ProjectProgress progress = projectProgressRepository.findByUserIdAndProjectId(userId, projectId)
                .orElseGet(() -> ProjectProgress.builder().userId(userId).project(project).build());

        List<Integer> completed = new ArrayList<>(parseIntList(progress.getCompletedMilestonesJson()));
        if (!completed.contains(milestoneIndex)) {
            completed.add(milestoneIndex);
        }
        int nextIndex = Math.min(milestones.size(), Math.max(progress.getCurrentMilestoneIndex(), milestoneIndex + 1));
        progress.setCurrentMilestoneIndex(nextIndex);
        try {
            progress.setCompletedMilestonesJson(objectMapper.writeValueAsString(completed));
        } catch (Exception ignored) {}
        progress.setStatus(completed.size() >= milestones.size() ? "COMPLETED" : "IN_PROGRESS");
        if (notes != null) progress.setNotes(notes);
        progress.setUpdatedAt(LocalDateTime.now());
        return projectProgressRepository.save(progress);
    }

    // ---------- Mock Interview Preparation (Feature 15) ----------

    @Transactional
    public Map<String, Object> startInterview(Long userId, String track, String difficulty) {
        String normTrack = track != null ? track.trim().toUpperCase() : "GEN_AI";
        String normDiff = difficulty != null ? difficulty.trim().toUpperCase() : "BEGINNER";
        List<Map<String, String>> questions = buildInterviewBank(normTrack);

        try {
            InterviewSession session = interviewRepository.save(InterviewSession.builder()
                    .userId(userId)
                    .track(normTrack)
                    .difficulty(normDiff)
                    .questionsJson(objectMapper.writeValueAsString(questions))
                    .answersJson("[]")
                    .readinessScore(0.0)
                    .status("IN_PROGRESS")
                    .build());
            return formatInterviewSession(session);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to create interview session.");
        }
    }

    public List<Map<String, Object>> listInterviewSessions(Long userId) {
        return interviewRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(this::formatInterviewSession).toList();
    }

    @Transactional
    public Map<String, Object> submitInterviewAnswer(Long userId, Long sessionId, String answer) {
        InterviewSession session = interviewRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Interview session not found."));
        if (!session.getUserId().equals(userId)) {
            throw new SecurityException("Access denied.");
        }
        List<Map<String, String>> questions = parseQuestionBank(session.getQuestionsJson());
        List<Map<String, Object>> answers = parseAnswerList(session.getAnswersJson());
        int idx = session.getCurrentQuestionIndex();
        if (idx >= questions.size()) {
            return formatInterviewSession(session);
        }

        Map<String, String> q = questions.get(idx);
        String expectedKeywords = q.getOrDefault("keywords", "");
        String ans = answer != null ? answer.trim() : "";
        double score = evaluateInterviewAnswer(ans, expectedKeywords);
        String feedback = score >= 75
                ? "Strong structured answer! Make sure you mention concrete metrics or trade-offs if probed."
                : "Good start — strengthen this by covering: " + q.getOrDefault("expectedSummary", expectedKeywords);

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("question", q.get("question"));
        entry.put("followUp", q.get("followUp"));
        entry.put("answer", ans);
        entry.put("score", score);
        entry.put("feedback", feedback);
        entry.put("expectedSummary", q.get("expectedSummary"));
        answers.add(entry);

        int nextIdx = idx + 1;
        double avgScore = Math.round(answers.stream()
                .mapToDouble(a -> ((Number) a.get("score")).doubleValue()).average().orElse(0.0) * 10.0) / 10.0;

        session.setCurrentQuestionIndex(nextIdx);
        session.setReadinessScore(avgScore);
        session.setStatus(nextIdx >= questions.size() ? "COMPLETED" : "IN_PROGRESS");
        try {
            session.setAnswersJson(objectMapper.writeValueAsString(answers));
        } catch (Exception ignored) {}
        session.setUpdatedAt(LocalDateTime.now());
        session = interviewRepository.save(session);
        return formatInterviewSession(session);
    }

    // ---------- Outcome-Focused Learning Analytics (Feature 14) ----------

    public Map<String, Object> getLearningInsights(Long userId) {
        List<LearningProgress> progress = learningProgressRepository.findByUserIdOrderByLastAccessedAtDesc(userId);
        List<AssessmentAttempt> attempts = assessmentAttemptRepository.findByUserIdOrderByAttemptedAtDesc(userId);
        List<DailyLearningTask> tasks = dailyTaskRepository.findByUserIdOrderByScheduledDateAscSequenceOrderAsc(userId);
        List<MisconceptionRecord> misconceptions = companionMemoryService.listMisconceptions(userId);
        Map<String, Object> revSummary = companionMemoryService.getWeeklyRevisionSummary(userId);
        List<InterviewSession> interviews = interviewRepository.findByUserIdOrderByUpdatedAtDesc(userId);

        long topicsMastered = progress.stream().filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus())).count();
        double avgAssessment = attempts.stream().mapToDouble(AssessmentAttempt::getScore).average().orElse(0.0);
        double latestDelta = 0.0;
        if (attempts.size() >= 2) {
            latestDelta = Math.round((attempts.get(0).getScore() - attempts.get(attempts.size() - 1).getScore()) * 10.0) / 10.0;
        }
        long tasksCompleted = tasks.stream().filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())).count();
        long activeMisconceptions = misconceptions.stream().filter(m -> !Boolean.TRUE.equals(m.getResolved())).count();
        double bestInterviewReadiness = interviews.stream().mapToDouble(InterviewSession::getReadinessScore).max().orElse(0.0);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("topicsStudiedCount", progress.size());
        out.put("topicsMasteredCount", topicsMastered);
        out.put("averageAssessmentScore", Math.round(avgAssessment * 10.0) / 10.0);
        out.put("knowledgeImprovementDelta", latestDelta);
        out.put("tasksCompletedCount", tasksCompleted);
        out.put("activeMisconceptionsCount", activeMisconceptions);
        out.put("resolvedMisconceptionsCount", misconceptions.size() - activeMisconceptions);
        out.put("revisionMasteredCards", revSummary.get("masteredCardsCount"));
        out.put("revisionDueToday", revSummary.get("dueTodayCount"));
        out.put("interviewReadinessBest", bestInterviewReadiness);
        out.put("misconceptions", misconceptions);
        return out;
    }

    private double evaluateInterviewAnswer(String answer, String expectedKeywords) {
        if (answer.isBlank()) return 0.0;
        String lower = answer.toLowerCase();
        String[] kws = expectedKeywords.split(",");
        long hits = Arrays.stream(kws).map(String::trim).filter(k -> !k.isEmpty() && lower.contains(k.toLowerCase())).count();
        double kwRatio = kws.length == 0 ? 1.0 : Math.min(1.0, (double) hits / Math.max(1, Math.min(3, kws.length)));
        double lengthBonus = answer.length() >= 80 ? 20.0 : (answer.length() >= 30 ? 10.0 : 0.0);
        return Math.min(100.0, Math.round((kwRatio * 80.0 + lengthBonus) * 10.0) / 10.0);
    }

    private List<Map<String, String>> buildInterviewBank(String track) {
        return switch (track) {
            case "JAVA" -> List.of(
                    Map.of("question", "Explain how HashMap works internally in Java 8+ including hash collisions and treeification.",
                            "keywords", "bucket,hashcode,equals,linked list,red-black tree",
                            "expectedSummary", "Buckets indexed by hash, equals() lookup, and balanced tree conversion above threshold 8.",
                            "followUp", "What happens if a mutable object's fields change after being used as a HashMap key?"),
                    Map.of("question", "Compare Virtual Threads in Java 21 with traditional platform threads for I/O-bound AI API calls.",
                            "keywords", "lightweight,carrier,blocking,mount,throughput",
                            "expectedSummary", "Virtual threads are JVM-managed lightweight threads unmounting on blocking HTTP calls for high concurrency.",
                            "followUp", "When can carrier thread pinning still hurt performance?")
            );
            case "SPRING_BOOT" -> List.of(
                    Map.of("question", "How do you externalize secrets and handle timeouts/retries when calling external LLM APIs from Spring Boot?",
                            "keywords", "environment,application.yml,timeout,retry,rate limit",
                            "expectedSummary", "Bind config via @ConfigurationProperties/env vars, enforce connect/read timeouts, bounded backoff retries, and rate limits.",
                            "followUp", "How would you implement a circuit breaker if an AI provider goes down?"),
                    Map.of("question", "Explain how Spring Security validates stateless JWT tokens across microservices.",
                            "keywords", "filter,signature,claims,stateless,secret",
                            "expectedSummary", "Per-request filter extracts Bearer token, verifies HMAC/RSA signature and expiration, and populates user identity without HTTP session state.",
                            "followUp", "How do you prevent IDOR when a userId query parameter is passed?")
            );
            case "MICROSERVICES" -> List.of(
                    Map.of("question", "How does Spring Cloud Gateway work with Eureka service discovery in a microservices architecture?",
                            "keywords", "route,predicate,discovery,load balancer,gateway",
                            "expectedSummary", "Gateway matches incoming path predicates and resolves lb://service-name via Eureka service registry.",
                            "followUp", "Where should CORS and centralized rate limiting live?")
            );
            case "LLM_RAG" -> List.of(
                    Map.of("question", "Walk through designing a production RAG pipeline from document ingestion to cited answers.",
                            "keywords", "chunk,overlap,embedding,vector,citation,delimiter",
                            "expectedSummary", "Extract/chunk with overlap, embed into vector store, hybrid retrieve with metadata filters, inject inside delimiters, and cite sources.",
                            "followUp", "How do you measure and mitigate RAG hallucinations?"),
                    Map.of("question", "Compare RAG vs. Fine-Tuning across freshness, cost, and hallucination control.",
                            "keywords", "weights,freshness,context,citation,cost",
                            "expectedSummary", "RAG updates knowledge dynamically with citations without retraining weights; fine-tuning teaches formatting or narrow domain behavior.",
                            "followUp", "When would you combine both RAG and fine-tuning?")
            );
            case "AI_AGENTS" -> List.of(
                    Map.of("question", "Explain the Plan -> Act -> Observe agent loop and essential safety guardrails for tool execution.",
                            "keywords", "tool,schema,limit,iteration,prompt injection,validation",
                            "expectedSummary", "LLM selects schema-validated tools iteratively until done, protected by step caps, least privilege, and prompt-injection delimiters.",
                            "followUp", "When should you prefer a single agent call over a multi-agent workflow?")
            );
            default -> List.of(
                    Map.of("question", "Explain the relationship between Artificial Intelligence, Machine Learning, Deep Learning, and Generative AI.",
                            "keywords", "umbrella,subset,neural,data,generate",
                            "expectedSummary", "AI is the broad umbrella; ML learns patterns from data; DL uses deep neural networks; GenAI creates new content.",
                            "followUp", "Give one real-world use case where classical ML is better than an LLM."),
                    Map.of("question", "What are tokens, context windows, and temperature in Large Language Models?",
                            "keywords", "subword,limit,probability,randomness,inference",
                            "expectedSummary", "Tokens are subword units; context window caps total prompt+reply tokens; temperature scales output randomness at inference.",
                            "followUp", "Why does a larger context window increase latency and token cost?")
            );
        };
    }

    private Map<String, Object> formatInterviewSession(InterviewSession s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("track", s.getTrack());
        m.put("difficulty", s.getDifficulty());
        m.put("currentQuestionIndex", s.getCurrentQuestionIndex());
        m.put("questions", parseQuestionBank(s.getQuestionsJson()));
        m.put("answers", parseAnswerList(s.getAnswersJson()));
        m.put("readinessScore", s.getReadinessScore());
        m.put("status", s.getStatus());
        m.put("updatedAt", s.getUpdatedAt());
        return m;
    }

    private List<String> parseStringList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return List.of(); }
    }

    private List<Integer> parseIntList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return List.of(); }
    }

    private List<Map<String, String>> parseQuestionBank(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return List.of(); }
    }

    private List<Map<String, Object>> parseAnswerList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception ex) { return List.of(); }
    }
}
