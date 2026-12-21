package com.oralai.exam;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.oralai.exam.domain.SubjectCatalog;
import com.oralai.exam.domain.SubjectNotFoundException;
import tools.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@Import(ExamSessionApiIntegrationTest.TestSubjects.class)
class ExamSessionApiIntegrationTest {
    private static final UUID SUBJECT_ID = UUID.fromString("6b20df76-e1f2-4c45-87b4-40f695dfbf24");

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("exam_test")
            .withUsername("exam")
            .withPassword("exam");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("oralai.security.jwt.jwk-set-uri", () -> "http://localhost:18182/jwks");
    }

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM exam_sessions");
    }

    @Test
    void createsReadsUpdatesAndDeletesDraftExamSession() throws Exception {
        String id = createSession();
        mvc.perform(get("/api/v1/exam-sessions/{id}", id).with(adminJwt("EXAM_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        mvc.perform(patch("/api/v1/exam-sessions/{id}", id)
                        .with(adminJwt("EXAM_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"title":"Updated exam","status":"SCHEDULED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Updated exam"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));

        mvc.perform(delete("/api/v1/exam-sessions/{id}", id)
                        .with(adminJwt("EXAM_MANAGE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPENDENCY_EXISTS"));
    }

    @Test
    void enforcesStatusTransitionsAndDraftDeletion() throws Exception {
        String id = createSession();
        updateStatus(id, "SCHEDULED").andExpect(status().isOk());
        updateStatus(id, "IN_PROGRESS").andExpect(status().isOk());
        updateStatus(id, "COMPLETED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        updateStatus(id, "SCHEDULED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        String draftId = createSession();
        mvc.perform(delete("/api/v1/exam-sessions/{id}", draftId)
                        .with(adminJwt("EXAM_MANAGE")))
                .andExpect(status().isOk());
    }

    @Test
    void validatesSubjectTimeRangeAndDuration() throws Exception {
        mvc.perform(post("/api/v1/exam-sessions")
                        .with(adminJwt("EXAM_MANAGE"))
                        .contentType("application/json")
                        .content(requestJson(UUID.randomUUID(), "2030-01-02T10:00:00Z", "2030-01-02T09:00:00Z", 60)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mvc.perform(post("/api/v1/exam-sessions")
                        .with(adminJwt("EXAM_MANAGE"))
                        .contentType("application/json")
                        .content(requestJson(SUBJECT_ID, "2030-01-02T10:00:00Z", "2030-01-02T11:00:00Z", 0)))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/exam-sessions")
                        .with(adminJwt("EXAM_MANAGE"))
                        .contentType("application/json")
                        .content(requestJson(UUID.randomUUID(), "2030-01-02T10:00:00Z", "2030-01-02T11:00:00Z", 60)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SUBJECT"));
    }

    @Test
    void pagesFiltersAndEnforcesPermissions() throws Exception {
        createSession();
        mvc.perform(get("/api/v1/exam-sessions")
                        .param("subjectId", SUBJECT_ID.toString())
                        .param("status", "DRAFT")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sortBy", "title")
                        .param("direction", "desc")
                        .with(adminJwt("EXAM_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mvc.perform(get("/api/v1/exam-sessions"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/exam-sessions")
                        .with(jwt().authorities(authority("EXAM_READ")))
                        .contentType("application/json")
                        .content(requestJson(SUBJECT_ID, "2030-01-02T10:00:00Z", "2030-01-02T11:00:00Z", 60)))
                .andExpect(status().isForbidden());
    }

    @Test
    void exportsGeneratedOpenApiDocument() throws Exception {
        String document = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ORALAI Exam Service API"))
                .andExpect(jsonPath("$.paths['/api/v1/exam-sessions']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/exam-sessions'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/exam-sessions'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/exam-sessions'].post.responses['503']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/exam-sessions'].post.responses['504']").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Path output = Path.of("build", "generated", "openapi", "exam-service.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, document);
    }

    @Test
    void enforcesExamOfficerAndCandidateOwnership() throws Exception {
        String examId = createSession();
        UUID officerId = UUID.randomUUID();
        UUID otherOfficerId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID otherCandidateId = UUID.randomUUID();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/exam-sessions/{id}/officers/{officerId}", examId, officerId)
                        .with(adminJwt("EXAM_ASSIGN")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/exam-sessions/{id}", examId)
                        .with(examActorJwt(officerId, "EXAM_OFFICER", "EXAM_READ")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/exam-sessions/{id}", examId)
                        .with(examActorJwt(otherOfficerId, "EXAM_OFFICER", "EXAM_READ")))
                .andExpect(status().isNotFound());

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/exam-sessions/{id}/candidates/{candidateId}", examId, candidateId)
                        .with(examActorJwt(officerId, "EXAM_OFFICER", "EXAM_ASSIGN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/exam-sessions/{id}", examId)
                        .with(examActorJwt(candidateId, "CANDIDATE", "EXAM_READ")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/exam-sessions/{id}", examId)
                        .with(examActorJwt(otherCandidateId, "CANDIDATE", "EXAM_READ")))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/exam-sessions/{id}", examId)
                        .with(examActorJwt(candidateId, "CANDIDATE", "EXAM_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"title":"Candidate modification"}
                                """))
                .andExpect(status().isNotFound());
    }

    private String createSession() throws Exception {
        String body = mvc.perform(post("/api/v1/exam-sessions")
                        .with(adminJwt("EXAM_MANAGE"))
                        .contentType("application/json")
                        .content(requestJson(SUBJECT_ID, "2030-01-02T10:00:00Z", "2030-01-02T11:00:00Z", 60)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).path("data").path("id").asString();
    }

    private org.springframework.test.web.servlet.ResultActions updateStatus(String id, String status) throws Exception {
        return mvc.perform(patch("/api/v1/exam-sessions/{id}", id)
                .with(adminJwt("EXAM_MANAGE"))
                .contentType("application/json")
                .content("{\"status\":\"" + status + "\"}"));
    }

    private static String requestJson(UUID subjectId, String startTime, String endTime, int duration) {
        return """
                {"subjectId":"%s","title":"Final examination","startTime":"%s","endTime":"%s","durationMinutes":%d}
                """.formatted(subjectId, startTime, endTime, duration);
    }

    private static SimpleGrantedAuthority authority(String permission) {
        return new SimpleGrantedAuthority(permission);
    }

    private static RequestPostProcessor adminJwt(String... permissions) {
        return jwt().jwt(token -> token
                        .subject(UUID.randomUUID().toString())
                        .claim("roles", List.of("ADMIN")))
                .authorities(java.util.Arrays.stream(permissions)
                        .map(SimpleGrantedAuthority::new)
                        .toArray(SimpleGrantedAuthority[]::new));
    }

    private static RequestPostProcessor examActorJwt(UUID userId, String role, String... permissions) {
        return jwt().jwt(token -> token.subject(userId.toString()).claim("roles", List.of(role)))
                .authorities(java.util.Arrays.stream(permissions)
                        .map(SimpleGrantedAuthority::new)
                        .toArray(SimpleGrantedAuthority[]::new));
    }

    @TestConfiguration
    static class TestSubjects {
        @Bean
        @Primary
        SubjectCatalog fakeSubjectCatalog() {
            return subjectId -> {
                if (!SUBJECT_ID.equals(subjectId)) {
                    throw new SubjectNotFoundException(subjectId);
                }
            };
        }
    }
}
