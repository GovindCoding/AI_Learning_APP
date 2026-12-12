package com.ailearning.tracker.learningservice.ai;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.ai")
@Getter
@Setter
public class AiProviderProperties {

    private String activeProvider = "none";
    private int timeoutSeconds = 30;
    private int maxRetries = 2;
    private int maxContextMessages = 12;
    private int maxOutputTokens = 900;
    private int rateLimitPerMinute = 20;
    private int dailyTokenQuotaPerUser = 50000;
    private boolean responseCacheEnabled = true;

    private OpenAiConfig openai = new OpenAiConfig();
    private GeminiConfig gemini = new GeminiConfig();
    private AnthropicConfig anthropic = new AnthropicConfig();
    private OllamaConfig ollama = new OllamaConfig();

    @Getter
    @Setter
    public static class OpenAiConfig {
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/v1";
        private String model = "gpt-4o-mini";
        private String complexModel = "gpt-4o";
    }

    @Getter
    @Setter
    public static class GeminiConfig {
        private String apiKey = "";
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        private String model = "gemini-2.0-flash";
        private String complexModel = "gemini-2.5-pro";
    }

    @Getter
    @Setter
    public static class AnthropicConfig {
        private String apiKey = "";
        private String baseUrl = "https://api.anthropic.com/v1";
        private String model = "claude-3-5-haiku-latest";
        private String complexModel = "claude-3-7-sonnet-latest";
    }

    @Getter
    @Setter
    public static class OllamaConfig {
        private String baseUrl = "";
        private String model = "llama3.2";
    }
}
