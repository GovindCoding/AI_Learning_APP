package com.ailearning.tracker.learningservice.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HttpLlmProviderClient implements LlmProviderClient {

    private static final Logger logger = LoggerFactory.getLogger(HttpLlmProviderClient.class);

    public static final String SETUP_REQUIRED_MESSAGE =
            "No external AI provider is currently configured on the server. "
            + "Ask your administrator to configure AI_PROVIDER (openai, gemini, anthropic, or ollama) "
            + "and the matching backend environment variable (OPENAI_API_KEY, GEMINI_API_KEY, ANTHROPIC_API_KEY, or OLLAMA_BASE_URL).";

    private final AiProviderProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ConcurrentHashMap<String, CachedLlmReply> responseCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, DailyUserTokenUsage> dailyTokenBuckets = new ConcurrentHashMap<>();

    private record CachedLlmReply(LlmResponse response, Instant expiresAt) {}
    private static final class DailyUserTokenUsage {
        LocalDate date;
        int tokensUsed;
        DailyUserTokenUsage(LocalDate date, int tokensUsed) {
            this.date = date;
            this.tokensUsed = tokensUsed;
        }
    }

    public HttpLlmProviderClient(AiProviderProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(5, properties.getTimeoutSeconds())))
                .build();
    }

    @Override
    public String resolveEffectiveProvider() {
        String configured = properties.getActiveProvider() != null
                ? properties.getActiveProvider().trim().toLowerCase()
                : "none";
        if ("openai".equals(configured) && isNotBlank(properties.getOpenai().getApiKey())) return "openai";
        if ("gemini".equals(configured) && isNotBlank(properties.getGemini().getApiKey())) return "gemini";
        if ("anthropic".equals(configured) && isNotBlank(properties.getAnthropic().getApiKey())) return "anthropic";
        if ("ollama".equals(configured) && isNotBlank(properties.getOllama().getBaseUrl())) return "ollama";
        if ("auto".equals(configured)) {
            if (isNotBlank(properties.getOpenai().getApiKey())) return "openai";
            if (isNotBlank(properties.getGemini().getApiKey())) return "gemini";
            if (isNotBlank(properties.getAnthropic().getApiKey())) return "anthropic";
            if (isNotBlank(properties.getOllama().getBaseUrl())) return "ollama";
        }
        return "none";
    }

    @Override
    public boolean isConfigured() {
        return !"none".equals(resolveEffectiveProvider());
    }

    @Override
    public Map<String, Object> getProviderStatus() {
        String provider = resolveEffectiveProvider();
        String model = switch (provider) {
            case "openai" -> properties.getOpenai().getModel();
            case "gemini" -> properties.getGemini().getModel();
            case "anthropic" -> properties.getAnthropic().getModel();
            case "ollama" -> properties.getOllama().getModel();
            default -> "none";
        };
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("configured", !"none".equals(provider));
        status.put("activeProvider", provider);
        status.put("activeModel", model);
        status.put("maxContextMessages", properties.getMaxContextMessages());
        status.put("maxOutputTokens", properties.getMaxOutputTokens());
        status.put("rateLimitPerMinute", properties.getRateLimitPerMinute());
        status.put("setupMessage", "none".equals(provider) ? SETUP_REQUIRED_MESSAGE : "Ready");
        return status;
    }

    @Override
    public LlmResponse generateCompletion(List<LlmChatMessage> messages, int maxTokens) {
        return generateCompletion(messages, maxTokens, "SIMPLE", null);
    }

    @Override
    public LlmResponse generateCompletion(
            List<LlmChatMessage> messages, int maxTokens, String complexityTier, Long userId) {
        String provider = resolveEffectiveProvider();
        if ("none".equals(provider)) {
            return LlmResponse.unconfigured(SETUP_REQUIRED_MESSAGE);
        }

        if (userId != null && properties.getDailyTokenQuotaPerUser() > 0 && isDailyQuotaExceeded(userId)) {
            return LlmResponse.failure(provider, resolveModelForTier(provider, complexityTier),
                    "Daily AI token quota reached (" + properties.getDailyTokenQuotaPerUser()
                            + " tokens/day). Review course materials or retry tomorrow.");
        }

        String selectedModel = resolveModelForTier(provider, complexityTier);
        String cacheKey = properties.isResponseCacheEnabled() ? computeCacheKey(provider, selectedModel, messages) : null;
        if (cacheKey != null) {
            CachedLlmReply cached = responseCache.get(cacheKey);
            if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
                return cached.response();
            }
        }

        int effectiveMaxTokens = maxTokens > 0 ? maxTokens : properties.getMaxOutputTokens();
        int attempts = Math.max(1, properties.getMaxRetries() + 1);
        Exception lastError = null;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                LlmResponse result = switch (provider) {
                    case "openai" -> callOpenAi(messages, effectiveMaxTokens, selectedModel);
                    case "gemini" -> callGemini(messages, effectiveMaxTokens, selectedModel);
                    case "anthropic" -> callAnthropic(messages, effectiveMaxTokens, selectedModel);
                    case "ollama" -> callOllama(messages, effectiveMaxTokens);
                    default -> LlmResponse.unconfigured(SETUP_REQUIRED_MESSAGE);
                };
                if (result.success()) {
                    if (userId != null) recordDailyTokens(userId, result.totalTokens());
                    if (cacheKey != null && responseCache.size() < 200) {
                        responseCache.put(cacheKey, new CachedLlmReply(result, Instant.now().plusSeconds(600)));
                    }
                }
                return result;
            } catch (Exception ex) {
                lastError = ex;
                logger.warn("LLM provider '{}' attempt {}/{} failed: {}", provider, attempt, attempts, ex.getClass().getSimpleName());
                if (attempt < attempts) {
                    try {
                        Thread.sleep(350L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        return LlmResponse.failure(
                provider,
                selectedModel,
                "AI provider request timed out or failed (" + (lastError != null ? lastError.getClass().getSimpleName() : "unknown") + "). Please retry shortly."
        );
    }

    private String resolveModelForTier(String provider, String complexityTier) {
        boolean complex = "COMPLEX".equalsIgnoreCase(complexityTier);
        return switch (provider) {
            case "openai" -> complex && isNotBlank(properties.getOpenai().getComplexModel())
                    ? properties.getOpenai().getComplexModel() : properties.getOpenai().getModel();
            case "gemini" -> complex && isNotBlank(properties.getGemini().getComplexModel())
                    ? properties.getGemini().getComplexModel() : properties.getGemini().getModel();
            case "anthropic" -> complex && isNotBlank(properties.getAnthropic().getComplexModel())
                    ? properties.getAnthropic().getComplexModel() : properties.getAnthropic().getModel();
            case "ollama" -> properties.getOllama().getModel();
            default -> "none";
        };
    }

    private boolean isDailyQuotaExceeded(Long userId) {
        DailyUserTokenUsage bucket = dailyTokenBuckets.get(userId);
        return bucket != null && LocalDate.now().equals(bucket.date)
                && bucket.tokensUsed >= properties.getDailyTokenQuotaPerUser();
    }

    private void recordDailyTokens(Long userId, int tokens) {
        LocalDate today = LocalDate.now();
        dailyTokenBuckets.compute(userId, (k, existing) -> {
            if (existing == null || !today.equals(existing.date)) {
                return new DailyUserTokenUsage(today, tokens);
            }
            existing.tokensUsed += tokens;
            return existing;
        });
    }

    private String computeCacheKey(String provider, String model, List<LlmChatMessage> messages) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((provider + ":" + model).getBytes(StandardCharsets.UTF_8));
            for (LlmChatMessage m : messages) {
                md.update((m.role() + ":" + m.content()).getBytes(StandardCharsets.UTF_8));
            }
            byte[] hash = md.digest();
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception ex) {
            return null;
        }
    }

    @Override
    public LlmResponse generateMultimodalCompletion(
            List<LlmChatMessage> messages, String imageBase64, String mimeType, int maxTokens) {
        String provider = resolveEffectiveProvider();
        if ("none".equals(provider)) {
            return LlmResponse.unconfigured(SETUP_REQUIRED_MESSAGE);
        }
        int effectiveMaxTokens = maxTokens > 0 ? maxTokens : properties.getMaxOutputTokens();
        String safeMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "image/png";
        try {
            return switch (provider) {
                case "openai" -> callOpenAiMultimodal(messages, imageBase64, safeMime, effectiveMaxTokens);
                case "gemini" -> callGeminiMultimodal(messages, imageBase64, safeMime, effectiveMaxTokens);
                case "anthropic" -> callAnthropicMultimodal(messages, imageBase64, safeMime, effectiveMaxTokens);
                case "ollama" -> callOllamaMultimodal(messages, imageBase64, effectiveMaxTokens);
                default -> LlmResponse.unconfigured(SETUP_REQUIRED_MESSAGE);
            };
        } catch (Exception ex) {
            logger.warn("Multimodal LLM provider '{}' failed: {}", provider, ex.getClass().getSimpleName());
            return LlmResponse.failure(provider, resolveModelName(provider),
                    "Visual analysis request failed (" + ex.getClass().getSimpleName() + "). Ensure a vision-capable model is configured.");
        }
    }

    @Override
    public double[] generateEmbedding(String text) {
        if (text == null || text.isBlank()) return null;
        String provider = resolveEffectiveProvider();
        if ("none".equals(provider)) return null;
        try {
            if ("openai".equals(provider)) {
                Map<String, Object> body = Map.of("model", "text-embedding-3-small", "input", text);
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(trimTrailingSlash(properties.getOpenai().getBaseUrl()) + "/embeddings"))
                        .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + properties.getOpenai().getApiKey())
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();
                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    JsonNode vecNode = objectMapper.readTree(res.body()).path("data").path(0).path("embedding");
                    if (vecNode.isArray() && vecNode.size() > 0) {
                        double[] vec = new double[vecNode.size()];
                        for (int i = 0; i < vecNode.size(); i++) vec[i] = vecNode.get(i).asDouble();
                        return vec;
                    }
                }
            } else if ("ollama".equals(provider)) {
                Map<String, Object> body = Map.of("model", properties.getOllama().getModel(), "input", text);
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(trimTrailingSlash(properties.getOllama().getBaseUrl()) + "/api/embed"))
                        .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();
                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    JsonNode vecNode = objectMapper.readTree(res.body()).path("embeddings").path(0);
                    if (vecNode.isArray() && vecNode.size() > 0) {
                        double[] vec = new double[vecNode.size()];
                        for (int i = 0; i < vecNode.size(); i++) vec[i] = vecNode.get(i).asDouble();
                        return vec;
                    }
                }
            }
        } catch (Exception ex) {
            logger.debug("External embedding unavailable, falling back to local hybrid vector.");
        }
        return null;
    }

    private LlmResponse callOpenAiMultimodal(
            List<LlmChatMessage> messages, String imageBase64, String mimeType, int maxTokens)
            throws IOException, InterruptedException {
        List<Map<String, Object>> formatted = new ArrayList<>();
        for (int i = 0; i < messages.size(); i++) {
            LlmChatMessage m = messages.get(i);
            if (i == messages.size() - 1 && "user".equalsIgnoreCase(m.role())) {
                formatted.add(Map.of("role", "user", "content", List.of(
                        Map.of("type", "text", "text", m.content()),
                        Map.of("type", "image_url", "image_url", Map.of("url", "data:" + mimeType + ";base64," + imageBase64))
                )));
            } else {
                formatted.add(Map.of("role", m.role(), "content", m.content()));
            }
        }
        Map<String, Object> body = Map.of("model", properties.getOpenai().getModel(), "max_tokens", maxTokens, "messages", formatted);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getOpenai().getBaseUrl()) + "/chat/completions"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + properties.getOpenai().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IOException("OpenAI Vision HTTP " + response.statusCode());
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("choices").path(0).path("message").path("content").asText("");
        int pt = root.path("usage").path("prompt_tokens").asInt(estimateTokens(messages));
        int ct = root.path("usage").path("completion_tokens").asInt(estimateTokens(content));
        return buildSuccess("openai", properties.getOpenai().getModel(), content, pt, ct, 0.000002);
    }

    private LlmResponse callGeminiMultimodal(
            List<LlmChatMessage> messages, String imageBase64, String mimeType, int maxTokens)
            throws IOException, InterruptedException {
        StringBuilder systemBuilder = new StringBuilder();
        List<Map<String, Object>> contents = new ArrayList<>();
        for (int i = 0; i < messages.size(); i++) {
            LlmChatMessage msg = messages.get(i);
            if ("system".equalsIgnoreCase(msg.role())) {
                systemBuilder.append(msg.content()).append("\n");
            } else if (i == messages.size() - 1) {
                contents.add(Map.of("role", "user", "parts", List.of(
                        Map.of("text", msg.content()),
                        Map.of("inline_data", Map.of("mime_type", mimeType, "data", imageBase64))
                )));
            } else {
                String role = "assistant".equalsIgnoreCase(msg.role()) ? "model" : "user";
                contents.add(Map.of("role", role, "parts", List.of(Map.of("text", msg.content()))));
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (!systemBuilder.isEmpty()) body.put("system_instruction", Map.of("parts", List.of(Map.of("text", systemBuilder.toString().trim()))));
        body.put("contents", contents);
        body.put("generationConfig", Map.of("maxOutputTokens", maxTokens));
        String endpoint = trimTrailingSlash(properties.getGemini().getBaseUrl())
                + "/models/" + properties.getGemini().getModel() + ":generateContent?key=" + properties.getGemini().getApiKey();
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))).build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IOException("Gemini Vision HTTP " + response.statusCode());
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
        return buildSuccess("gemini", properties.getGemini().getModel(), content, estimateTokens(messages), estimateTokens(content), 0.0000015);
    }

    private LlmResponse callAnthropicMultimodal(
            List<LlmChatMessage> messages, String imageBase64, String mimeType, int maxTokens)
            throws IOException, InterruptedException {
        StringBuilder sys = new StringBuilder();
        List<Map<String, Object>> msgs = new ArrayList<>();
        for (int i = 0; i < messages.size(); i++) {
            LlmChatMessage m = messages.get(i);
            if ("system".equalsIgnoreCase(m.role())) sys.append(m.content()).append("\n");
            else if (i == messages.size() - 1) {
                msgs.add(Map.of("role", "user", "content", List.of(
                        Map.of("type", "image", "source", Map.of("type", "base64", "media_type", mimeType, "data", imageBase64)),
                        Map.of("type", "text", "text", m.content())
                )));
            } else {
                msgs.add(Map.of("role", m.role(), "content", m.content()));
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getAnthropic().getModel());
        body.put("max_tokens", maxTokens);
        if (!sys.isEmpty()) body.put("system", sys.toString().trim());
        body.put("messages", msgs);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getAnthropic().getBaseUrl()) + "/messages"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("x-api-key", properties.getAnthropic().getApiKey())
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))).build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IOException("Anthropic Vision HTTP " + response.statusCode());
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("content").path(0).path("text").asText("");
        return buildSuccess("anthropic", properties.getAnthropic().getModel(), content, estimateTokens(messages), estimateTokens(content), 0.000003);
    }

    private LlmResponse callOllamaMultimodal(List<LlmChatMessage> messages, String imageBase64, int maxTokens)
            throws IOException, InterruptedException {
        List<Map<String, Object>> msgs = new ArrayList<>();
        for (int i = 0; i < messages.size(); i++) {
            LlmChatMessage m = messages.get(i);
            if (i == messages.size() - 1) {
                msgs.add(Map.of("role", "user", "content", m.content(), "images", List.of(imageBase64)));
            } else {
                msgs.add(Map.of("role", m.role(), "content", m.content()));
            }
        }
        Map<String, Object> body = Map.of("model", properties.getOllama().getModel(), "stream", false,
                "options", Map.of("num_predict", maxTokens), "messages", msgs);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getOllama().getBaseUrl()) + "/api/chat"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))).build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IOException("Ollama Vision HTTP " + response.statusCode());
        String content = objectMapper.readTree(response.body()).path("message").path("content").asText("");
        return buildSuccess("ollama", properties.getOllama().getModel(), content, estimateTokens(messages), estimateTokens(content), 0.0);
    }

    private LlmResponse callOpenAi(List<LlmChatMessage> messages, int maxTokens, String model) throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("max_tokens", maxTokens);
        body.put("messages", messages.stream()
                .map(m -> Map.of("role", m.role(), "content", m.content()))
                .toList());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getOpenai().getBaseUrl()) + "/chat/completions"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + properties.getOpenai().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("OpenAI HTTP " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("choices").path(0).path("message").path("content").asText("");
        int promptTokens = root.path("usage").path("prompt_tokens").asInt(estimateTokens(messages));
        int completionTokens = root.path("usage").path("completion_tokens").asInt(estimateTokens(content));
        return buildSuccess("openai", model, content, promptTokens, completionTokens, 0.000002);
    }

    private LlmResponse callGemini(List<LlmChatMessage> messages, int maxTokens, String model) throws IOException, InterruptedException {
        StringBuilder systemBuilder = new StringBuilder();
        List<Map<String, Object>> contents = new ArrayList<>();
        for (LlmChatMessage msg : messages) {
            if ("system".equalsIgnoreCase(msg.role())) {
                systemBuilder.append(msg.content()).append("\n");
            } else {
                String role = "assistant".equalsIgnoreCase(msg.role()) ? "model" : "user";
                contents.add(Map.of("role", role, "parts", List.of(Map.of("text", msg.content()))));
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (!systemBuilder.isEmpty()) {
            body.put("system_instruction", Map.of("parts", List.of(Map.of("text", systemBuilder.toString().trim()))));
        }
        body.put("contents", contents);
        body.put("generationConfig", Map.of("maxOutputTokens", maxTokens));

        String endpoint = trimTrailingSlash(properties.getGemini().getBaseUrl())
                + "/models/" + model
                + ":generateContent?key=" + properties.getGemini().getApiKey();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Gemini HTTP " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
        int promptTokens = root.path("usageMetadata").path("promptTokenCount").asInt(estimateTokens(messages));
        int completionTokens = root.path("usageMetadata").path("candidatesTokenCount").asInt(estimateTokens(content));
        return buildSuccess("gemini", model, content, promptTokens, completionTokens, 0.0000015);
    }

    private LlmResponse callAnthropic(List<LlmChatMessage> messages, int maxTokens, String model) throws IOException, InterruptedException {
        StringBuilder systemBuilder = new StringBuilder();
        List<Map<String, Object>> chatMessages = new ArrayList<>();
        for (LlmChatMessage msg : messages) {
            if ("system".equalsIgnoreCase(msg.role())) {
                systemBuilder.append(msg.content()).append("\n");
            } else {
                chatMessages.add(Map.of("role", "assistant".equalsIgnoreCase(msg.role()) ? "assistant" : "user",
                        "content", msg.content()));
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("max_tokens", maxTokens);
        if (!systemBuilder.isEmpty()) {
            body.put("system", systemBuilder.toString().trim());
        }
        body.put("messages", chatMessages);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getAnthropic().getBaseUrl()) + "/messages"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("x-api-key", properties.getAnthropic().getApiKey())
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Anthropic HTTP " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("content").path(0).path("text").asText("");
        int promptTokens = root.path("usage").path("input_tokens").asInt(estimateTokens(messages));
        int completionTokens = root.path("usage").path("output_tokens").asInt(estimateTokens(content));
        return buildSuccess("anthropic", model, content, promptTokens, completionTokens, 0.000003);
    }

    private LlmResponse callOllama(List<LlmChatMessage> messages, int maxTokens) throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getOllama().getModel());
        body.put("stream", false);
        body.put("options", Map.of("num_predict", maxTokens));
        body.put("messages", messages.stream()
                .map(m -> Map.of("role", m.role(), "content", m.content()))
                .toList());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(properties.getOllama().getBaseUrl()) + "/api/chat"))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Ollama HTTP " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        String content = root.path("message").path("content").asText("");
        int promptTokens = root.path("prompt_eval_count").asInt(estimateTokens(messages));
        int completionTokens = root.path("eval_count").asInt(estimateTokens(content));
        return buildSuccess("ollama", properties.getOllama().getModel(), content, promptTokens, completionTokens, 0.0);
    }

    private LlmResponse buildSuccess(
            String provider, String model, String content, int promptTokens, int completionTokens, double pricePerToken) {
        int total = promptTokens + completionTokens;
        double cost = Math.round(total * pricePerToken * 1_000_000.0) / 1_000_000.0;
        return new LlmResponse(true, true, content, provider, model, promptTokens, completionTokens, total, cost, null);
    }

    private int estimateTokens(List<LlmChatMessage> messages) {
        int chars = messages.stream().mapToInt(m -> m.content() != null ? m.content().length() : 0).sum();
        return Math.max(1, chars / 4);
    }

    private int estimateTokens(String text) {
        return text == null ? 0 : Math.max(1, text.length() / 4);
    }

    private String resolveModelName(String provider) {
        return switch (provider) {
            case "openai" -> properties.getOpenai().getModel();
            case "gemini" -> properties.getGemini().getModel();
            case "anthropic" -> properties.getAnthropic().getModel();
            case "ollama" -> properties.getOllama().getModel();
            default -> "none";
        };
    }

    private boolean isNotBlank(String val) {
        return val != null && !val.isBlank();
    }

    private String trimTrailingSlash(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
