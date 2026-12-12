package com.ailearning.tracker.learningservice.ai;

public record LlmResponse(
        boolean providerConfigured,
        boolean success,
        String content,
        String providerUsed,
        String modelUsed,
        int promptTokens,
        int completionTokens,
        int totalTokens,
        double estimatedCostUsd,
        String errorMessage
) {
    public static LlmResponse unconfigured(String setupMessage) {
        return new LlmResponse(false, false, setupMessage, "none", "none", 0, 0, 0, 0.0, null);
    }

    public static LlmResponse failure(String provider, String model, String errorMessage) {
        return new LlmResponse(true, false, "", provider, model, 0, 0, 0, 0.0, errorMessage);
    }
}
