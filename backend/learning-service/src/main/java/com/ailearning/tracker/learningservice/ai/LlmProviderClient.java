package com.ailearning.tracker.learningservice.ai;

import java.util.List;
import java.util.Map;

public interface LlmProviderClient {
    boolean isConfigured();
    String resolveEffectiveProvider();
    Map<String, Object> getProviderStatus();
    LlmResponse generateCompletion(List<LlmChatMessage> messages, int maxTokens);

    default LlmResponse generateCompletion(
            List<LlmChatMessage> messages, int maxTokens, String complexityTier, Long userId) {
        return generateCompletion(messages, maxTokens);
    }

    default LlmResponse generateMultimodalCompletion(
            List<LlmChatMessage> messages, String imageBase64, String mimeType, int maxTokens) {
        return LlmResponse.unconfigured(HttpLlmProviderClient.SETUP_REQUIRED_MESSAGE);
    }

    default double[] generateEmbedding(String text) {
        return null;
    }
}
