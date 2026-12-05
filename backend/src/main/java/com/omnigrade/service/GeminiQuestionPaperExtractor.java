package com.omnigrade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.QuestionType;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GeminiQuestionPaperExtractor implements QuestionPaperExtractor {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String model;
    private final String apiKey;

    public GeminiQuestionPaperExtractor(
            ObjectMapper objectMapper,
            @Value("${omnigrade.ai.model:gemini-3.5-flash-lite}") String model,
            @Value("${omnigrade.ai.gemini-api-key:}") String apiKey) {
        this.objectMapper = objectMapper;
        this.model = model;
        this.apiKey = (apiKey != null && !apiKey.isBlank()) ? apiKey : System.getenv("GEMINI_API_KEY");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    @Override
    public List<ExtractedQuestion> extractFromPaper(byte[] fileBytes, String contentType) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("GEMINI_API_KEY is not configured");
        }

        String prompt = """
                You are an expert academic assessment parser for omniGrade.
                Extract all questions from the uploaded question paper (image or PDF) and propose a grading rubric for each question whose criterion maxMarks sum exactly to the question's maxMarks.
                Return JSON matching:
                {
                  "questions": [
                    {
                      "title": "short question title",
                      "promptText": "full question text",
                      "questionType": "DIAGRAM|WRITTEN|CODE|MIXED",
                      "maxMarks": 10.0,
                      "criteria": [
                        {
                          "criterionCode": "c1",
                          "title": "Criterion title",
                          "description": "What earns full marks",
                          "maxMarks": 5.0
                        }
                      ]
                    }
                  ]
                }
                """;

        Map<String, Object> payload = Map.of(
                "contents", List.of(Map.of("parts", List.of(
                        Map.of("text", prompt),
                        Map.of("inline_data", Map.of(
                                "mime_type", contentType,
                                "data", Base64.getEncoder().encodeToString(fileBytes)))))),
                "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.1));

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent?key=" + apiKey;

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> res = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                throw new IllegalStateException("HTTP " + res.statusCode() + ": " + res.body());
            }
            JsonNode root = objectMapper.readTree(res.body());
            String text = root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
            JsonNode parsed = objectMapper.readTree(text);

            List<ExtractedQuestion> results = new ArrayList<>();
            for (JsonNode q : parsed.path("questions")) {
                QuestionType type;
                try {
                    type = QuestionType.valueOf(q.path("questionType").asText("WRITTEN").toUpperCase());
                } catch (Exception e) {
                    type = QuestionType.WRITTEN;
                }
                BigDecimal qMax = BigDecimal.valueOf(q.path("maxMarks").asDouble(10.0));
                List<ExtractedCriterion> criteria = new ArrayList<>();
                int idx = 1;
                BigDecimal critSum = BigDecimal.ZERO;
                for (JsonNode c : q.path("criteria")) {
                    BigDecimal cMax = BigDecimal.valueOf(c.path("maxMarks").asDouble(0.0));
                    critSum = critSum.add(cMax);
                    criteria.add(new ExtractedCriterion(
                            c.path("criterionCode").asText("c" + idx),
                            c.path("title").asText("Criterion " + idx),
                            c.path("description").asText("Correct solution"),
                            cMax));
                    idx++;
                }
                if (criteria.isEmpty() || critSum.compareTo(qMax) != 0) {
                    criteria = List.of(new ExtractedCriterion("c1", "Complete Solution", "Meets all question requirements", qMax));
                }
                results.add(new ExtractedQuestion(
                        q.path("title").asText("Extracted Question"),
                        q.path("promptText").asText(""),
                        type,
                        qMax,
                        criteria));
            }
            return results;
        } catch (Exception exc) {
            throw new IllegalStateException("Failed to extract question paper: " + exc.getMessage(), exc);
        }
    }
}
