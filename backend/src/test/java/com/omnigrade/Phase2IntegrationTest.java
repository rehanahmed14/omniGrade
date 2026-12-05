package com.omnigrade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class Phase2IntegrationTest {

    @TestConfiguration
    static class MockVisionConfig {
        @Bean
        @Primary
        VisionEvaluator mockVisionEvaluator() {
            return (question, rubricCriteria, files) -> new VisionEvaluator.EvaluationOutput(
                    "mock-gemini",
                    "gemini-3.5-flash-lite",
                    "phase2-test",
                    "POOR",
                    "Handwritten AVL diagram slightly blurry on right subtree",
                    new BigDecimal("0.620"),
                    true,
                    "Low image clarity",
                    List.of(
                            new VisionEvaluator.CriterionScore(
                                    "c1",
                                    new BigDecimal("4.00"),
                                    new BigDecimal("0.600"),
                                    "Rotation looks right but node 30 is faint",
                                    List.of("Root=20, Left=10, Right=30")),
                            new VisionEvaluator.CriterionScore(
                                    "c2",
                                    new BigDecimal("3.00"),
                                    new BigDecimal("0.650"),
                                    "Balance factors partially legible",
                                    List.of("BF labels near nodes"))));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void studentSubmission_asyncEvaluation_andTeacherManualReview() throws Exception {
        String teacherToken = registerAndGetToken("p2teacher@omnigrade.edu", "Password123!", "Prof. Knuth", "TEACHER");
        String studentToken = registerAndGetToken("p2student@omnigrade.edu", "Password123!", "Grace Hopper", "STUDENT");
        String otherStudentToken = registerAndGetToken("p2other@omnigrade.edu", "Password123!", "Other Student", "STUDENT");

        // Setup class, published assignment, 10-mark question, and active rubric
        MvcResult classRes = mockMvc.perform(post("/api/v1/classes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Algorithms", "courseCode": "CS301"}
                                """))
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
                        .content("""
                                {"title": "Lab 1", "description": "AVL", "published": true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult qRes = mockMvc.perform(post("/api/v1/assignments/" + assignmentId + "/questions")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "AVL Tree", "promptText": "Insert 10,20,30", "questionType": "DIAGRAM", "maxMarks": 10.0}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String questionId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "v1",
                                  "criteria": [
                                    {"criterionCode": "c1", "title": "Rotations", "description": "Correct rotation", "maxMarks": 5.0},
                                    {"criterionCode": "c2", "title": "Balance Factors", "description": "BF labels", "maxMarks": 5.0}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated());

        // Student uploads PNG submission
        MockMultipartFile file = new MockMultipartFile(
                "files",
                "avl_answer.png",
                "image/png",
                new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10});

        MvcResult subRes = mockMvc.perform(multipart("/api/v1/questions/" + questionId + "/submissions")
                        .file(file)
                        .param("notes", "My handwritten answer")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();

        String submissionId = objectMapper.readTree(subRes.getResponse().getContentAsString()).get("id").asText();

        // Poll briefly for async evaluation to finish
        JsonNode evaluated = null;
        for (int i = 0; i < 20; i++) {
            MvcResult getRes = mockMvc.perform(get("/api/v1/submissions/" + submissionId)
                            .header("Authorization", "Bearer " + studentToken))
                    .andExpect(status().isOk())
                    .andReturn();
            evaluated = objectMapper.readTree(getRes.getResponse().getContentAsString());
            if ("NEEDS_MANUAL_REVIEW".equals(evaluated.get("status").asText())) {
                break;
            }
            Thread.sleep(100);
        }

        assertThat(evaluated).isNotNull();
        assertThat(evaluated.get("status").asText()).isEqualTo("NEEDS_MANUAL_REVIEW");
        assertThat(evaluated.get("evaluation").get("aiTotalMarks").asDouble()).isEqualTo(7.0);
        assertThat(evaluated.get("evaluation").get("needsManualReview").asBoolean()).isTrue();

        String fileId = evaluated.get("files").get(0).get("id").asText();

        // Other student cannot access submission
        mockMvc.perform(get("/api/v1/submissions/" + submissionId)
                        .header("Authorization", "Bearer " + otherStudentToken))
                .andExpect(status().isForbidden());

        // Teacher downloads file and checks review queue
        mockMvc.perform(get("/api/v1/submissions/" + submissionId + "/files/" + fileId)
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/classes/" + classId + "/review-queue")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Teacher overrides marks -> FINALIZED with 8.5 total
        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/review")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "teacherOverrideNotes": "Verified node 30 and BF labels manually.",
                                  "criteria": [
                                    {"criterionCode": "c1", "finalAwardedMarks": 5.0},
                                    {"criterionCode": "c2", "finalAwardedMarks": 3.5}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZED"))
                .andExpect(jsonPath("$.evaluation.finalTotalMarks").value(8.5))
                .andExpect(jsonPath("$.evaluation.needsManualReview").value(false));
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
