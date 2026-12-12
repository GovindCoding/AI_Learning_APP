package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Order(5)
public class CompanionAdminService implements CommandLineRunner {

    private final PromptTemplateRepository promptRepository;
    private final CompanionFeatureToggleRepository toggleRepository;
    private final CompanionAuditLogRepository auditRepository;
    private final MentorMessageRepository messageRepository;
    private final MentorFeedbackRepository feedbackRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final RagDocumentRepository ragDocumentRepository;
    private final LlmProviderClient llmProviderClient;

    public CompanionAdminService(
            PromptTemplateRepository promptRepository,
            CompanionFeatureToggleRepository toggleRepository,
            CompanionAuditLogRepository auditRepository,
            MentorMessageRepository messageRepository,
            MentorFeedbackRepository feedbackRepository,
            AssessmentQuestionRepository questionRepository,
            RagDocumentRepository ragDocumentRepository,
            LlmProviderClient llmProviderClient) {
        this.promptRepository = promptRepository;
        this.toggleRepository = toggleRepository;
        this.auditRepository = auditRepository;
        this.messageRepository = messageRepository;
        this.feedbackRepository = feedbackRepository;
        this.questionRepository = questionRepository;
        this.ragDocumentRepository = ragDocumentRepository;
        this.llmProviderClient = llmProviderClient;
    }

    @Override
    public void run(String... args) {
        seedDefaults();
    }

    @Transactional
    public void seedDefaults() {
        if (toggleRepository.count() == 0) {
            toggleRepository.saveAll(List.of(
                    CompanionFeatureToggle.builder().featureKey("SOCRATIC_MODE").enabled(true)
                            .description("Allow Socratic, Guided, and Practice mentor teaching flows").build(),
                    CompanionFeatureToggle.builder().featureKey("RAG_RETRIEVAL").enabled(true)
                            .description("Ground answers with approved learning documents and citations").build(),
                    CompanionFeatureToggle.builder().featureKey("CODE_PLAYGROUND").enabled(true)
                            .description("Enable multi-language interactive code playground & analysis").build(),
                    CompanionFeatureToggle.builder().featureKey("VOICE_MENTOR").enabled(true)
                            .description("Enable browser speech-to-text & text-to-speech controls").build(),
                    CompanionFeatureToggle.builder().featureKey("VISUAL_ASSISTANT").enabled(true)
                            .description("Enable image/diagram upload analysis for multimodal LLMs").build(),
                    CompanionFeatureToggle.builder().featureKey("MULTI_AGENT_ORCHESTRATION").enabled(true)
                            .description("Enable intent-based multi-agent routing & reviewer verification").build()
            ));
        }

        if (promptRepository.count() == 0) {
            promptRepository.saveAll(List.of(
                    PromptTemplate.builder().templateKey("MENTOR_CORE")
                            .title("Core AI Mentor Persona")
                            .systemPrompt("You are an encouraging AI Learning Companion taking learners from zero knowledge to AI engineering. "
                                    + "Cite retrieved approved sources explicitly when used and separate general LLM knowledge when no source matches.")
                            .description("Base system instruction prepended to all mentor conversations.")
                            .approved(true).active(true).build(),
                    PromptTemplate.builder().templateKey("SOCRATIC_TEACHER")
                            .title("Socratic Teaching Prompt")
                            .systemPrompt("Guide the learner through one thoughtful diagnostic question and hint before giving the full answer, "
                                    + "unless the learner explicitly asks for a direct explanation.")
                            .description("Active when Interaction Mode is SOCRATIC.")
                            .approved(true).active(true).build()
            ));
        }
    }

    public boolean isFeatureEnabled(String key) {
        return toggleRepository.findById(key).map(CompanionFeatureToggle::getEnabled).orElse(true);
    }

    public String getActivePromptInstruction(String key, String fallback) {
        return promptRepository.findByTemplateKeyAndApprovedTrueAndActiveTrue(key)
                .map(PromptTemplate::getSystemPrompt)
                .orElse(fallback);
    }

    public void logAudit(Long userId, String action, String resourceType, String resourceId, String details) {
        auditRepository.save(CompanionAuditLog.builder()
                .userId(userId)
                .action(action)
                .resourceType(resourceType)
                .resourceId(resourceId)
                .details(details)
                .build());
    }

    public Map<String, Object> getAdminDashboard(Long adminUserId) {
        List<MentorMessage> allMessages = messageRepository.findAll();
        long totalTokens = allMessages.stream().mapToLong(m -> m.getTotalTokens() != null ? m.getTotalTokens() : 0).sum();
        double totalCost = Math.round(allMessages.stream()
                .mapToDouble(m -> m.getEstimatedCostUsd() != null ? m.getEstimatedCostUsd() : 0.0).sum() * 1_000_000.0) / 1_000_000.0;

        List<MentorFeedback> feedbacks = feedbackRepository.findAllByOrderByCreatedAtDesc();
        Map<String, Long> feedbackCounts = new LinkedHashMap<>();
        for (MentorFeedback fb : feedbacks) {
            String cat = fb.getFeedbackCategory() != null ? fb.getFeedbackCategory() : (Boolean.TRUE.equals(fb.getHelpful()) ? "HELPFUL" : "NOT_HELPFUL");
            feedbackCounts.put(cat, feedbackCounts.getOrDefault(cat, 0L) + 1);
        }

        List<AssessmentQuestion> draftQuestions = questionRepository.findAll().stream()
                .filter(q -> "DRAFT_AI".equalsIgnoreCase(q.getReviewStatus()))
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("providerStatus", llmProviderClient.getProviderStatus());
        out.put("featureToggles", toggleRepository.findAll());
        out.put("promptTemplates", promptRepository.findAllByOrderByUpdatedAtDesc());
        out.put("ragDocuments", ragDocumentRepository.findAllByOrderByUpdatedAtDesc());
        out.put("usage", Map.of(
                "totalMessages", allMessages.size(),
                "totalTokens", totalTokens,
                "estimatedCostUsd", totalCost
        ));
        out.put("feedbackSummary", feedbackCounts);
        out.put("recentFeedbacks", feedbacks.stream().limit(20).toList());
        out.put("draftAiQuestions", draftQuestions);
        out.put("auditLogs", auditRepository.findTop100ByOrderByCreatedAtDesc());
        return out;
    }

    @Transactional
    public CompanionFeatureToggle updateToggle(Long adminId, String featureKey, boolean enabled) {
        CompanionFeatureToggle toggle = toggleRepository.findById(featureKey)
                .orElse(CompanionFeatureToggle.builder().featureKey(featureKey).description("Custom toggle").build());
        toggle.setEnabled(enabled);
        toggle.setUpdatedBy(adminId);
        toggle.setUpdatedAt(LocalDateTime.now());
        logAudit(adminId, "UPDATE_TOGGLE", "FEATURE_TOGGLE", featureKey, "enabled=" + enabled);
        return toggleRepository.save(toggle);
    }

    @Transactional
    public PromptTemplate upsertPromptTemplate(Long adminId, String key, String title, String systemPrompt, String description, boolean approved, boolean active) {
        PromptTemplate tpl = promptRepository.findAllByOrderByUpdatedAtDesc().stream()
                .filter(p -> p.getTemplateKey().equalsIgnoreCase(key))
                .findFirst()
                .orElse(PromptTemplate.builder().templateKey(key.trim().toUpperCase()).build());
        tpl.setTitle(title);
        tpl.setSystemPrompt(systemPrompt);
        tpl.setDescription(description);
        tpl.setApproved(approved);
        tpl.setActive(active);
        tpl.setUpdatedBy(adminId);
        tpl.setUpdatedAt(LocalDateTime.now());
        logAudit(adminId, "UPSERT_PROMPT_TEMPLATE", "PROMPT_TEMPLATE", tpl.getTemplateKey(), "approved=" + approved);
        return promptRepository.save(tpl);
    }
}
