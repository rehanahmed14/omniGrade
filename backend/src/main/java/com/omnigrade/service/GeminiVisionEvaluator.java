package com.omnigrade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.SubmissionFileEntity;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GeminiVisionEvaluator implements VisionEvaluator {

    private static final String PROMPT_VERSION = "phase2-v1";

    private final ObjectMapper objectMapper;
    private final LocalStorageService storageService;
    private final HttpClient httpClient;
    private final String model;
    private final String apiKey;

    public GeminiVisionEvaluator(
            ObjectMapper objectMapper,
            LocalStorageService storageService,
            @Value("${omnigrade.ai.model:gemini-3.5-flash-lite}") String model,
            @Value("${omnigrade.ai.gemini-api-key:}") String apiKey) {
        this.objectMapper = objectMapper;
        this.storageService = storageService;
        this.model = model;
        this.apiKey = (apiKey != null && !apiKey.isBlank()) ? apiKey : System.getenv("GEMINI_API_KEY");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    @Override
    public EvaluationOutput evaluate(
            QuestionEntity question,
            List<RubricCriterionEntity> rubricCriteria,
            List<SubmissionFileEntity> files) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("GEMINI_API_KEY is not configured");
        }

        String prompt = buildPrompt(question, rubricCriteria);
        List<Map<String, Object>> parts = new ArrayList<>();
        parts.add(Map.of("text", prompt));
        for (SubmissionFileEntity f : files) {
            byte[] bytes = storageService.readBytes(f.getStoragePath());
            parts.add(Map.of(
                    "inline_data",
                    Map.of(
                            "mime_type", f.getContentType(),
                            "data", Base64.getEncoder().encodeToString(bytes))));
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("contents", List.of(Map.of("parts", parts)));
        payload.put("generationConfig", Map.of(
                "responseMimeType", "application/json",
                "temperature", 0.1));

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent?key=" + apiKey;

        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpResponse<String> response = sendWithRetry(endpoint, body);
            JsonNode root = objectMapper.readTree(response.body());
            String rawText = root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
            JsonNode parsed = objectMapper.readTree(rawText);

            List<CriterionScore> scores = new ArrayList<>();
            for (JsonNode node : parsed.path("criteria")) {
                List<String> evidence = new ArrayList<>();
                for (JsonNode ev : node.path("evidence")) {
                    evidence.add(ev.asText());
                }
                scores.add(new CriterionScore(
                        node.path("criterionCode").asText(),
                        BigDecimal.valueOf(node.path("awardedMarks").asDouble()),
                        BigDecimal.valueOf(node.path("confidence").asDouble(0.8)),
                        node.path("feedback").asText("Evaluated against rubric."),
                        evidence));
            }

            return new EvaluationOutput(
                    "gemini",
                    model,
                    PROMPT_VERSION,
                    parsed.path("imageQuality").asText("GOOD"),
                    parsed.path("visualSummary").asText(""),
                    BigDecimal.valueOf(parsed.path("overallConfidence").asDouble(0.85)),
                    parsed.path("needsManualReview").asBoolean(false),
                    parsed.path("manualReviewReason").asText(null),
                    scores);
        } catch (Exception exc) {
            throw new IllegalStateException("Gemini evaluation failed: " + exc.getMessage(), exc);
        }
    }

    private HttpResponse<String> sendWithRetry(String endpoint, String body) throws Exception {
        for (int attempt = 1; attempt <= 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return res;
            }
            if ((res.statusCode() == 429 || res.statusCode() == 503) && attempt < 4) {
                Thread.sleep(5000L * attempt);
                continue;
            }
            throw new IllegalStateException("HTTP " + res.statusCode() + ": " + res.body());
        }
        throw new IllegalStateException("Exceeded retry attempts");
    }

    private String buildPrompt(QuestionEntity question, List<RubricCriterionEntity> criteria) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are an expert STEM grading assistant for omniGrade.\n");
        sb.append("Evaluate the student's uploaded answer strictly against the rubric below.\n");
        sb.append("Question Title: ").append(question.getTitle()).append("\n");
        sb.append("Question Type: ").append(question.getQuestionType()).append("\n");
        sb.append("Prompt: ").append(question.getPromptText()).append("\n");
        sb.append("Max Marks: ").append(question.getMaxMarks()).append("\n\n");
        sb.append("Rubric Criteria:\n");
        for (RubricCriterionEntity c : criteria) {
            sb.append("- Code: ").append(c.getCriterionCode())
                    .append(" | Title: ").append(c.getTitle())
                    .append(" | MaxMarks: ").append(c.getMaxMarks())
                    .append(" | Description: ").append(c.getDescription())
                    .append("\n");
        }
        sb.append("\nReturn JSON matching:\n");
        sb.append("""
                {
                  "imageQuality": "GOOD|FAIR|POOR|UNREADABLE",
                  "visualSummary": "short description of what is visible in the student submission",
                  "overallConfidence": 0.0,
                  "needsManualReview": false,
                  "manualReviewReason": null,
                  "criteria": [
                    {
                      "criterionCode": "c1",
                      "awardedMarks": 0.0,
                      "confidence": 0.0,
                      "feedback": "clear explanation",
                      "evidence": ["specific visual observation"]
                    }
                  ]
                }
                """);
        return sb.toString();
    }
}
