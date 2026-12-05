package com.omnigrade;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase1IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullPhase1Workflow_authClassesAssignmentsQuestionsAndVersionedRubrics() throws Exception {
        String teacherToken = registerAndGetToken("teacher@omnigrade.edu", "Password123!", "Dr. Ada Lovelace", "TEACHER");
        String studentToken = registerAndGetToken("student@omnigrade.edu", "Password123!", "Alan Turing", "STUDENT");

        // Student cannot create a class
        mockMvc.perform(post("/api/v1/classes")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Unauthorized Class", "courseCode": "CS000"}
                                """))
                .andExpect(status().isForbidden());

        // Teacher creates a class
        MvcResult classRes = mockMvc.perform(post("/api/v1/classes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Data Structures & Algorithms", "courseCode": "CS201"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseCode").value("CS201"))
                .andReturn();

        JsonNode classJson = objectMapper.readTree(classRes.getResponse().getContentAsString());
        String classId = classJson.get("id").asText();
        String joinCode = classJson.get("joinCode").asText();

        // Student joins via joinCode
        mockMvc.perform(post("/api/v1/classes/join")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"joinCode\": \"" + joinCode + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(classId));

        // Teacher creates unpublished assignment
        MvcResult assignRes = mockMvc.perform(post("/api/v1/classes/" + classId + "/assignments")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "AVL Trees Quiz", "description": "Insert and balance", "published": false}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.published").value(false))
                .andReturn();

        String assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).get("id").asText();

        // Student sees 0 published assignments initially
        mockMvc.perform(get("/api/v1/classes/" + classId + "/assignments")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Teacher publishes assignment
        mockMvc.perform(patch("/api/v1/assignments/" + assignmentId + "/publish")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));

        // Student now sees the assignment
        mockMvc.perform(get("/api/v1/classes/" + classId + "/assignments")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Teacher adds a 10-mark question
        MvcResult qRes = mockMvc.perform(post("/api/v1/assignments/" + assignmentId + "/questions")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "AVL Insertion",
                                  "promptText": "Insert 10, 20, 30 into an empty AVL tree and show rotations.",
                                  "questionType": "DIAGRAM",
                                  "maxMarks": 10.0
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String questionId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asText();

        // Mismatched rubric total must fail with 400
        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "Bad sum",
                                  "criteria": [
                                    {"criterionCode": "c1", "title": "Tree", "description": "Final tree", "maxMarks": 9.0}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RUBRIC_TOTAL_MISMATCH"));

        // Create Rubric v1 (sum = 10)
        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "Initial rubric",
                                  "criteria": [
                                    {"criterionCode": "c1", "title": "Rotations", "description": "Left rotation shown", "maxMarks": 5.0},
                                    {"criterionCode": "c2", "title": "Balance Factors", "description": "All BFs labeled", "maxMarks": 5.0}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(1))
                .andExpect(jsonPath("$.active").value(true));

        // Create Rubric v2 (sum = 10) -> becomes active
        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "Refined weights",
                                  "criteria": [
                                    {"criterionCode": "c1", "title": "Rotations", "description": "Left rotation shown", "maxMarks": 6.0},
                                    {"criterionCode": "c2", "title": "Balance Factors", "description": "All BFs labeled", "maxMarks": 4.0}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(2))
                .andExpect(jsonPath("$.active").value(true));

        // Active rubric should be v2
        mockMvc.perform(get("/api/v1/questions/" + questionId + "/rubrics/active")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber").value(2))
                .andExpect(jsonPath("$.criteria[0].maxMarks").value(6.0));

        // Re-activate v1
        mockMvc.perform(post("/api/v1/questions/" + questionId + "/rubrics/1/activate")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber").value(1))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void supabaseJwtAutoProvisionsUser() throws Exception {
        var key = Keys.hmacShaKeyFor("test-supabase-jwt-secret-at-least-32-bytes-long".getBytes(StandardCharsets.UTF_8));
        String sbJwt = Jwts.builder()
                .subject("sb-user-123")
                .claim("email", "sb.prof@omnigrade.edu")
                .claim("user_metadata", Map.of("full_name", "Prof. Supabase", "role", "TEACHER"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + sbJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sb.prof@omnigrade.edu"))
                .andExpect(jsonPath("$.fullName").value("Prof. Supabase"))
                .andExpect(jsonPath("$.role").value("TEACHER"));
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
