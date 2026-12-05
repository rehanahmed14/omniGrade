package com.omnigrade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.PracticeAttemptEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GeminiSocraticTutor implements SocraticTutor {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String model;
    private final String apiKey;

    public GeminiSocraticTutor(
            ObjectMapper objectMapper,
            @Value("${omnigrade.ai.model:gemini-3.5-flash-lite}") String model,
            @Value("${omnigrade.ai.gemini-api-key:}") String apiKey) {
        this.objectMapper = objectMapper;
        this.model = model;
        this.apiKey = (apiKey != null && !apiKey.isBlank()) ? apiKey : System.getenv("GEMINI_API_KEY");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    @Override
    public SocraticFeedback guide(
            QuestionEntity question,
            List<RubricCriterionEntity> criteria,
            List<PracticeAttemptEntity> priorAttempts,
            String studentAnswerText) {
        if (apiKey == null || apiKey.isBlank()) {
            return new SocraticFeedback(
                    "Check each rubric requirement step by step and verify any edge cases or labels.",
                    List.of(),
                    "GETTING_CLOSE");
        }

        StringBuilder prompt = new StringBuilder();
        prompt.append("You are a Socratic STEM tutor for omniGrade Practice Lab.\n");
        prompt.append("Do NOT give away the final answer or exact solution. Ask a guiding question or give a progressive hint.\n");
        prompt.append("Question: ").append(question.getTitle()).append(" — ").append(question.getPromptText()).append("\n");
        prompt.append("Rubric focus areas:\n");
        for (RubricCriterionEntity c : criteria) {
            prompt.append("- ").append(c.getTitle()).append(": ").append(c.getDescription()).append("\n");
        }
        if (!priorAttempts.isEmpty()) {
            prompt.append("Previous attempts count: ").append(priorAttempts.size()).append("\n");
        }
        prompt.append("Student's current draft:\n").append(studentAnswerText).append("\n\n");
        prompt.append("""
                Return JSON:
                {
                  "socraticHint": "1-3 sentences guiding the student without spoiling the answer",
                  "misconceptions": ["brief misconception if any"],
                  "readinessLevel": "NEEDS_WORK|GETTING_CLOSE|READY"
                }
                """);

        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt.toString())))),
                    "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.3)));
            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent?key=" + apiKey;
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = objectMapper.readTree(res.body());
            String text = root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
            JsonNode parsed = objectMapper.readTree(text);
            List<String> misconceptions = new ArrayList<>();
            for (JsonNode m : parsed.path("misconceptions")) {
                misconceptions.add(m.asText());
            }
            return new SocraticFeedback(
                    parsed.path("socraticHint").asText("Review the rubric criteria and test your reasoning."),
                    misconceptions,
                    parsed.path("readinessLevel").asText("GETTING_CLOSE"));
        } catch (Exception exc) {
            return new SocraticFeedback(
                    "Re-check your assumptions against the question constraints and rubric criteria.",
                    List.of(),
                    "GETTING_CLOSE");
        }
    }
}
