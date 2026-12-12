package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.ai.LlmChatMessage;
import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.ai.LlmResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class CodePlaygroundService {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("JAVA", "PYTHON", "JAVASCRIPT", "TYPESCRIPT", "SQL");

    private final LlmProviderClient llmProviderClient;
    private final ObjectMapper objectMapper;
    private final String sandboxExecutionUrl;
    private final int sandboxTimeoutSeconds;
    private final int sandboxMemoryMb;

    public CodePlaygroundService(
            LlmProviderClient llmProviderClient,
            ObjectMapper objectMapper,
            @Value("${app.sandbox.execution-url:}") String sandboxExecutionUrl,
            @Value("${app.sandbox.timeout-seconds:5}") int sandboxTimeoutSeconds,
            @Value("${app.sandbox.memory-limit-mb:128}") int sandboxMemoryMb) {
        this.llmProviderClient = llmProviderClient;
        this.objectMapper = objectMapper;
        this.sandboxExecutionUrl = sandboxExecutionUrl != null ? sandboxExecutionUrl.trim() : "";
        this.sandboxTimeoutSeconds = Math.max(1, sandboxTimeoutSeconds);
        this.sandboxMemoryMb = Math.max(32, sandboxMemoryMb);
    }

    public List<Map<String, Object>> getExercises() {
        return List.of(
                Map.of(
                        "id", "py-cosine",
                        "language", "PYTHON",
                        "title", "Compute Cosine Similarity Between Two Embeddings",
                        "description", "Calculate cosine similarity for two tiny embedding vectors without extra dependencies.",
                        "expectedOutput", "Cosine similarity: 0.99",
                        "starterCode", """
import math

def cosine_similarity(a, b):
    dot = sum(x * y for x, y in zip(a, b))
    norm_a = math.sqrt(sum(x * x for x in a))
    norm_b = math.sqrt(sum(y * y for y in b))
    return round(dot / (norm_a * norm_b), 2)

print("Cosine similarity:", cosine_similarity([1.0, 2.0, 3.0], [1.1, 2.0, 2.9]))"""
                ),
                Map.of(
                        "id", "java-rag-prompt",
                        "language", "JAVA",
                        "title", "Spring Boot Safe RAG Prompt Assembler",
                        "description", "Wrap retrieved document chunks in explicit delimiters to mitigate prompt injection.",
                        "expectedOutput", "Delimited prompt ready with 2 grounded sources.",
                        "starterCode", """
import java.util.List;

public class SafeRagPrompt {
    public static String buildPrompt(String userQuestion, List<String> retrievedChunks) {
        StringBuilder sb = new StringBuilder("Answer ONLY using <<<CONTEXT>>>.\\n<<<CONTEXT>>>\\n");
        for (int i = 0; i < retrievedChunks.size(); i++) {
            sb.append("[Source ").append(i + 1).append("] ").append(retrievedChunks.get(i)).append("\\n");
        }
        sb.append("<<<END_CONTEXT>>>\\nQuestion: ").append(userQuestion);
        return sb.toString();
    }
    public static void main(String[] args) {
        String p = buildPrompt("What is RAG?", List.of("RAG grounds LLM answers.", "Use citations."));
        System.out.println("Delimited prompt ready with 2 grounded sources.");
    }
}"""
                ),
                Map.of(
                        "id", "ts-agent-tool",
                        "language", "TYPESCRIPT",
                        "title", "Validate AI Agent Tool Schema in TypeScript",
                        "description", "Ensure tool arguments are schema-checked before executing any action.",
                        "expectedOutput", "Tool searchDocs validated: true",
                        "starterCode", """
interface SearchArgs { query: string; topK: number; }
function validateTool(args: SearchArgs): boolean {
  return typeof args.query === 'string' && args.query.trim().length > 0 && args.topK >= 1 && args.topK <= 10;
}
console.log('Tool searchDocs validated:', validateTool({ query: 'embeddings', topK: 3 }));"""
                ),
                Map.of(
                        "id", "js-token-estimator",
                        "language", "JAVASCRIPT",
                        "title", "Estimate LLM Token Budget",
                        "description", "Compute an approximate prompt token count (~4 characters per token) to stay inside context limits.",
                        "expectedOutput", "Estimated tokens: 12",
                        "starterCode", """
function estimateTokens(text) {
  return Math.max(1, Math.ceil(text.trim().length / 4));
}
console.log('Estimated tokens:', estimateTokens('Retrieval Augmented Generation keeps answers accurate.'));"""
                ),
                Map.of(
                        "id", "sql-weak-topics",
                        "language", "SQL",
                        "title", "Query Learner Weak Topics From Assessments",
                        "description", "Find topics with average assessment score below 70% ordered from lowest to highest.",
                        "expectedOutput", "Rows returned for topics < 70%",
                        "starterCode", """
SELECT topic, ROUND(AVG(score), 1) AS avg_score
FROM assessment_attempts_topics
GROUP BY topic
HAVING AVG(score) < 70
ORDER BY avg_score ASC;"""
                )
        );
    }

    public Map<String, Object> analyzeOrExecute(
            String language,
            String code,
            String mode, // EXECUTE | EXPLAIN | REVIEW | COMPARE
            String actualOutput,
            String expectedOutput) {

        String normLang = language != null ? language.trim().toUpperCase() : "PYTHON";
        if (!SUPPORTED_LANGUAGES.contains(normLang)) {
            throw new IllegalArgumentException("Unsupported language: " + language + ". Supported: " + SUPPORTED_LANGUAGES);
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Code editor cannot be empty.");
        }

        List<String> staticFindings = runStaticChecks(normLang, code);
        String formattedCode = formatCodeLightly(code);
        boolean sandboxConfigured = !sandboxExecutionUrl.isBlank();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("language", normLang);
        result.put("formattedCode", formattedCode);
        result.put("staticFindings", staticFindings);
        result.put("sandboxConfigured", sandboxConfigured);
        result.put("downloadFilename", suggestedFilename(normLang));

        if ("COMPARE".equalsIgnoreCase(mode) && expectedOutput != null) {
            boolean matches = actualOutput != null
                    && actualOutput.trim().replaceAll("\\s+", " ")
                    .equals(expectedOutput.trim().replaceAll("\\s+", " "));
            result.put("comparisonMatched", matches);
            result.put("comparisonMessage", matches
                    ? "Exact match with expected output!"
                    : "Output differs from expected result. Review formatting, spacing, or logic.");
        }

        if ("EXECUTE".equalsIgnoreCase(mode)) {
            if (!sandboxConfigured) {
                // Strictly refuse unsafe in-process backend code execution
                result.put("executed", false);
                result.put("output", "Isolated execution sandbox is not configured (CODE_SANDBOX_URL is unset). "
                        + "For security, arbitrary code is never executed directly inside the application backend. "
                        + "Use the static analysis & AI Mentor feedback below, or download the runnable file locally.");
            } else {
                result.putAll(callExternalSandbox(normLang, code));
            }
        }

        if ("EXPLAIN".equalsIgnoreCase(mode) || "REVIEW".equalsIgnoreCase(mode) || llmProviderClient.isConfigured()) {
            result.put("aiAnalysis", buildAiCodeFeedback(normLang, mode, code, staticFindings));
        } else {
            result.put("aiAnalysis", Map.of(
                    "providerConfigured", false,
                    "message", "Static checks completed (" + staticFindings.size() + " note(s)). Configure an external AI provider for line-by-line AI code explanation and exercise generation."
            ));
        }
        return result;
    }

    private Map<String, Object> callExternalSandbox(String language, String code) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(sandboxTimeoutSeconds))
                    .build();
            Map<String, Object> body = Map.of(
                    "language", language.toLowerCase(),
                    "code", code,
                    "timeoutSeconds", sandboxTimeoutSeconds,
                    "memoryLimitMb", sandboxMemoryMb,
                    "networkDisabled", true
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(sandboxExecutionUrl))
                    .timeout(Duration.ofSeconds(sandboxTimeoutSeconds + 2))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                Map<?, ?> parsed = objectMapper.readValue(res.body(), Map.class);
                return Map.of("executed", true, "output", String.valueOf(parsed.get("output")));
            }
            return Map.of("executed", false, "output", "Sandbox returned HTTP " + res.statusCode());
        } catch (Exception ex) {
            return Map.of("executed", false, "output", "Isolated sandbox unreachable (" + ex.getClass().getSimpleName() + ").");
        }
    }

    private Map<String, Object> buildAiCodeFeedback(String language, String mode, String code, List<String> staticFindings) {
        if (!llmProviderClient.isConfigured()) {
            return Map.of("providerConfigured", false, "message", "External AI provider not configured.");
        }
        String instruction = "EXPLAIN".equalsIgnoreCase(mode)
                ? "Explain this " + language + " code step-by-step for an AI learner, highlighting inputs, logic, and output."
                : "Review this " + language + " code for bugs, security issues, and improvements without inventing fake execution output.";
        LlmResponse res = llmProviderClient.generateCompletion(List.of(
                new LlmChatMessage("system", instruction + " Static notes already found: " + staticFindings),
                new LlmChatMessage("user", "<<<LEARNER_CODE>>>\n" + code + "\n<<<END_LEARNER_CODE>>>")
        ), 600);
        return Map.of(
                "providerConfigured", res.providerConfigured(),
                "success", res.success(),
                "content", res.success() ? res.content() : (res.errorMessage() != null ? res.errorMessage() : "Unavailable")
        );
    }

    private List<String> runStaticChecks(String lang, String code) {
        List<String> notes = new ArrayList<>();
        if (code.contains("sk-") || code.contains("AIza") || code.contains("OPENAI_API_KEY=")) {
            notes.add("Security warning: avoid hardcoding API keys inside source code; load from environment variables.");
        }
        if ("JAVA".equals(lang) && !code.contains("class ")) {
            notes.add("Java syntax check: declare at least one class wrapper to compile.");
        }
        if ("PYTHON".equals(lang) && code.contains("\t")) {
            notes.add("Formatting tip: prefer 4 spaces over tabs in Python (PEP 8).");
        }
        if ("SQL".equals(lang) && code.toLowerCase().contains("select *")) {
            notes.add("SQL tip: select explicit column names instead of SELECT * in production queries.");
        }
        if (notes.isEmpty()) {
            notes.add("Static checks passed: clean structure and no obvious credential leaks detected.");
        }
        return notes;
    }

    private String formatCodeLightly(String code) {
        String[] lines = code.replace("\r\n", "\n").split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line.replaceAll("\\s+$", "")).append("\n");
        }
        return sb.toString().trim();
    }

    private String suggestedFilename(String lang) {
        return switch (lang) {
            case "JAVA" -> "AiExercise.java";
            case "PYTHON" -> "ai_exercise.py";
            case "TYPESCRIPT" -> "ai_exercise.ts";
            case "JAVASCRIPT" -> "ai_exercise.js";
            case "SQL" -> "query.sql";
            default -> "snippet.txt";
        };
    }
}
