package com.omnigrade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.QuestionType;
import com.omnigrade.service.QuestionPaperExtractor;
import com.omnigrade.service.SocraticTutor;
import com.omnigrade.service.VisionEvaluator;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase3To5IntegrationTest {

    @TestConfiguration
    static class MockAiConfig {
        @Bean
        @Primary
        VisionEvaluator mockVisionEvaluator() {
            return (q, criteria, files) -> new VisionEvaluator.EvaluationOutput(
                    "mock-gemini",
                    "gemini-3.5-flash-lite",
                    "phase3-test",
                    "GOOD",
                    "Clear diagram",
                    new BigDecimal("0.920"),
                    false,
                    null,
                    List.of(
                            new VisionEvaluator.CriterionScore(
                                    "c1", new BigDecimal("4.00"), new BigDecimal("0.920"), "Good rotation", List.of("Root=20")),
                            new VisionEvaluator.CriterionScore(
                                    "c2", new BigDecimal("3.00"), new BigDecimal("0.900"), "Missing one BF", List.of("Node 30"))));
        }

        @Bean
        @Primary
        SocraticTutor mockSocraticTutor() {
            return (q, criteria, prior, answer) -> new SocraticTutor.SocraticFeedback(
                    "Check the balance factor of node 20 after inserting 30.",
                    List.of("Balance factor sign"),
                    prior.isEmpty() ? "GETTING_CLOSE" : "READY");
        }

        @Bean
        @Primary
        QuestionPaperExtractor mockPaperExtractor() {
            return (bytes, type) -> List.of(
                    new QuestionPaperExtractor.ExtractedQuestion(
                            "Extracted ER Diagram",
                            "Draw an ER diagram for a Library system.",
                            QuestionType.DIAGRAM,
                            new BigDecimal("10.00"),
                            List.of(new QuestionPaperExtractor.ExtractedCriterion(
                                    "c1", "Entities & Keys", "All entities and PKs present", new BigDecimal("10.00")))));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void defenseAudit_practiceLab_andAnalyticsCsv() throws Exception {
        String teacherToken = registerAndGetToken("p3teacher@omnigrade.edu", "Password123!", "Dr. Dijkstra", "TEACHER");
        String studentToken = registerAndGetToken("p3student@omnigrade.edu", "Password123!", "Barbara Liskov", "STUDENT");

        // Setup class, assignment, question, rubric
        MvcResult classRes = mockMvc.perform(post("/api/v1/classes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Trees\", \"courseCode\": \"CS401\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode classJson = objectMapper.readTree(classRes.getResponse().getContentAsString());
        String classId = classJson.get("id").asText();
        String joinCode = classJson.get("joinCode").asText();

        mockMvc.perform(post("/api/v1/classes/join")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"joinCode\": \"" + joinCode + "\"}"))
                .andExpect(status().isCreated());

        MvcResult assignRes = mockMvc.perform(post("/api/v1/classes/" + classId + "/assignments")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"AVL Defense\", \"published\": true}"))
                .andExpect(status().isCreated())
                .andReturn();
        String assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult qRes = mockMvc.perform(post("/api/v1/assignments/" + assignmentId + "/questions")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"AVL\", \"promptText\": \"Insert 10,20,30\", \"questionType\": \"DIAGRAM\", \"maxMarks\": 10.0}"))
                .andExpect(status().isCreated())
                .andReturn();
        String questionId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "criteria": [
                                    {"criterionCode": "c1", "title": "Rotations", "description": "Left rotation", "maxMarks": 5.0},
                                    {"criterionCode": "c2", "title": "Balance Factors", "description": "BF labels", "maxMarks": 5.0}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated());

        // Phase 4: Practice Lab
        MvcResult sessionRes = mockMvc.perform(post("/api/v1/questions/" + questionId + "/practice")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        String sessionId = objectMapper.readTree(sessionRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/practice/" + sessionId + "/attempts")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentAnswerText\": \"I put 20 as root and 10 left, 30 right.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptCount").value(1))
                .andExpect(jsonPath("$.attempts[0].readinessLevel").value("GETTING_CLOSE"));

        // Submit graded answer
        MockMultipartFile file = new MockMultipartFile("files", "ans.png", "image/png", new byte[] {1, 2, 3, 4});
        MvcResult subRes = mockMvc.perform(multipart("/api/v1/questions/" + questionId + "/submissions")
                        .file(file)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        String submissionId = objectMapper.readTree(subRes.getResponse().getContentAsString()).get("id").asText();

        for (int i = 0; i < 20; i++) {
            MvcResult poll = mockMvc.perform(get("/api/v1/submissions/" + submissionId)
                            .header("Authorization", "Bearer " + studentToken))
                    .andReturn();
            if ("EVALUATED".equals(objectMapper.readTree(poll.getResponse().getContentAsString()).get("status").asText())) {
                break;
            }
            Thread.sleep(100);
        }

        // Phase 3: Open defense, post message, resolve with updated marks, verify audit trail
        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/defense")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"criterionCode\": \"c2\", \"argument\": \"BF of node 30 is written lightly on the right.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.studentMessageCount").value(1));

        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/defense/resolve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "approved": true,
                                  "resolutionNotes": "Confirmed BF=0 on node 30.",
                                  "criteria": [
                                    {"criterionCode": "c1", "finalAwardedMarks": 4.0},
                                    {"criterionCode": "c2", "finalAwardedMarks": 5.0}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED_APPROVED"));

        mockMvc.perform(get("/api/v1/submissions/" + submissionId + "/audit")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].action").value("DEFENSE_RESOLVED_APPROVED"))
                .andExpect(jsonPath("$[2].newTotalMarks").value(9.0));

        // Phase 5: Analytics & CSV export
        mockMvc.perform(get("/api/v1/classes/" + classId + "/analytics")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledStudents").value(1))
                .andExpect(jsonPath("$.finalizedSubmissions").value(1))
                .andExpect(jsonPath("$.averageScorePct").value(90.0));

        MvcResult csvRes = mockMvc.perform(get("/api/v1/classes/" + classId + "/gradebook.csv")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("Barbara Liskov", "9.00");

        // AI Question Paper Extraction
        MockMultipartFile paper = new MockMultipartFile("file", "exam.png", "image/png", new byte[] {1, 2, 3, 4});
        mockMvc.perform(multipart("/api/v1/assignments/" + assignmentId + "/extract-paper")
                        .file(paper)
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].title").value("Extracted ER Diagram"));
    }

    private String registerAndGetToken(String email, String password, String fullName, String role) throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.LinkedHashMap<String, Object>() {{
            put("email", email);
            put("password", password);
            put("fullName", fullName);
            put("role", role);
        }});
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
