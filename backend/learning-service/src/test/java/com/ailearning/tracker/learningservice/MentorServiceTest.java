package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.ai.*;
import com.ailearning.tracker.learningservice.model.*;
import com.ailearning.tracker.learningservice.repository.*;
import com.ailearning.tracker.learningservice.service.MentorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class MentorServiceTest {

    private final List<MentorConversation> conversations = new ArrayList<>();
    private final List<MentorMessage> messages = new ArrayList<>();
    private final List<LlmChatMessage> capturedPrompt = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);
    private boolean simulateConfiguredProvider = false;
    private AiProviderProperties props;
    private MentorService service;

    @BeforeEach
    void setUp() {
        conversations.clear();
        messages.clear();
        capturedPrompt.clear();
        simulateConfiguredProvider = false;

        LearningModule mod = LearningModule.builder()
                .id(1L).phaseNumber(2).phaseName("Phase 2").title("Introduction to LLMs")
                .description("Learn tokens and embeddings.").subtopics("Tokens, Embeddings")
                .learningObjectives("Understand tokenization").build();

        MentorConversationRepository convRepo = proxy(MentorConversationRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                MentorConversation c = (MentorConversation) a[0];
                if (c.getId() == null) c.setId(seq.getAndIncrement());
                conversations.removeIf(x -> x.getId().equals(c.getId()));
                conversations.add(c);
                yield c;
            }
            case "findById" -> conversations.stream().filter(x -> x.getId().equals(a[0])).findFirst();
            case "findByUserIdOrderByUpdatedAtDesc" -> conversations.stream().filter(x -> x.getUserId().equals(a[0])).toList();
            case "delete" -> {
                MentorConversation c = (MentorConversation) a[0];
                conversations.removeIf(x -> x.getId().equals(c.getId()));
                yield null;
            }
            default -> List.of();
        });

        MentorMessageRepository msgRepo = proxy(MentorMessageRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                MentorMessage msg = (MentorMessage) a[0];
                if (msg.getId() == null) msg.setId(seq.getAndIncrement());
                messages.add(msg);
                yield msg;
            }
            case "findById" -> messages.stream().filter(x -> x.getId().equals(a[0])).findFirst();
            case "findByConversationIdOrderByCreatedAtAscIdAsc" -> messages.stream()
                    .filter(x -> x.getConversation().getId().equals(a[0])).toList();
            default -> List.of();
        });

        MentorFeedbackRepository fbRepo = proxy(MentorFeedbackRepository.class, (m, a) -> a[0]);
        LearningModuleRepository moduleRepo = proxy(LearningModuleRepository.class, (m, a) -> Optional.of(mod));
        LearningPlanRepository planRepo = proxy(LearningPlanRepository.class, (m, a) -> Optional.of(
                LearningPlan.builder().userId((Long) a[0]).currentLevel("Absolute Beginner").selectedInterests("LLMs").build()));
        LearningProgressRepository progressRepo = proxy(LearningProgressRepository.class, (m, a) -> List.of());
        LearningRecommendationRepository recRepo = proxy(LearningRecommendationRepository.class, (m, a) -> List.of(
                LearningRecommendation.builder().userId((Long) a[0]).topic("Embeddings").reason("Needs practice").build()));

        LlmProviderClient llmClient = new LlmProviderClient() {
            @Override public boolean isConfigured() { return simulateConfiguredProvider; }
            @Override public String resolveEffectiveProvider() { return simulateConfiguredProvider ? "openai" : "none"; }
            @Override public Map<String, Object> getProviderStatus() {
                return Map.of("configured", simulateConfiguredProvider, "activeProvider", resolveEffectiveProvider());
            }
            @Override public LlmResponse generateCompletion(List<LlmChatMessage> promptMsgs, int maxTokens) {
                capturedPrompt.clear();
                capturedPrompt.addAll(promptMsgs);
                if (!simulateConfiguredProvider) {
                    return LlmResponse.unconfigured(HttpLlmProviderClient.SETUP_REQUIRED_MESSAGE);
                }
                return new LlmResponse(true, true, "A token is a subword piece processed by an LLM.",
                        "openai", "gpt-4o-mini", 120, 30, 150, 0.0003, null);
            }
        };

        props = new AiProviderProperties();
        props.setRateLimitPerMinute(5);
        service = new MentorService(convRepo, msgRepo, fbRepo, moduleRepo, planRepo, progressRepo, recRepo,
                llmClient, props, new AiRateLimiter());
    }

    @Test
    void returnsClearSetupGuideInsteadOfFabricatingWhenUnconfigured() {
        Map<String, Object> res = service.chat(5L, null, 1L, "Tokens", null, "Java", "What is a token?", false);
        assertEquals(false, res.get("providerConfigured"));
        MentorMessage assistant = (MentorMessage) res.get("latestMessage");
        assertTrue(assistant.getMessage().contains("No external AI provider is currently configured"));
    }

    @Test
    void injectsSafeModuleAndWeakTopicContextTracksTokensAndGuardsOwnership() {
        simulateConfiguredProvider = true;
        Map<String, Object> res = service.chat(5L, null, 1L, "Tokens", null, "Java", "What is a token?", false);
        assertEquals(true, res.get("providerConfigured"));

        String systemPrompt = capturedPrompt.get(0).content();
        assertTrue(systemPrompt.contains("Absolute Beginner"));
        assertTrue(systemPrompt.contains("<<<APPROVED_MODULE_CONTENT>>>"));
        assertTrue(systemPrompt.contains("Introduction to LLMs"));
        assertTrue(systemPrompt.contains("Embeddings"));

        MentorMessage assistant = (MentorMessage) res.get("latestMessage");
        assertEquals(150, assistant.getTotalTokens());
        assertEquals("openai", assistant.getProviderUsed());

        MentorConversation conv = (MentorConversation) res.get("conversation");
        assertThrows(SecurityException.class, () -> service.getConversation(88L, conv.getId()));
        assertThrows(SecurityException.class, () -> service.deleteConversation(88L, conv.getId()));
    }

    @Test
    void enforcesPerUserRateLimit() {
        simulateConfiguredProvider = true;
        for (int i = 0; i < 5; i++) {
            service.chat(42L, null, 1L, null, null, null, "Question " + i, false);
        }
        assertThrows(MentorService.RateLimitExceededException.class,
                () -> service.chat(42L, null, 1L, null, null, null, "One too many", false));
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
