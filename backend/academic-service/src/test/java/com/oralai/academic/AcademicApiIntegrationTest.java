package com.oralai.academic;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class AcademicApiIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("academic_test")
            .withUsername("academic")
            .withPassword("academic");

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
        registry.add("oralai.security.jwt.jwk-set-uri", () -> "http://localhost:18181/jwks");
    }

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM questions");
        jdbc.update("DELETE FROM learning_outcomes");
        jdbc.update("DELETE FROM subjects");
    }

    @Test
    void createsReadsUpdatesAndDeletesSubject() throws Exception {
        String id = createSubject("MATH", "Mathematics");

        mvc.perform(get("/api/v1/subjects/{id}", id).with(adminJwt("SUBJECT_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("MATH"));

        mvc.perform(patch("/api/v1/subjects/{id}", id)
                        .with(adminJwt("SUBJECT_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"name":"Applied Mathematics"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Applied Mathematics"));

        mvc.perform(delete("/api/v1/subjects/{id}", id).with(adminJwt("SUBJECT_MANAGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void rejectsDuplicateCodeAndSubjectDeletionWithQuestions() throws Exception {
        String subjectId = createSubject("BIO", "Biology");
        mvc.perform(post("/api/v1/subjects")
                        .with(adminJwt("SUBJECT_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"code":"bio","name":"Duplicate"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_SUBJECT_CODE"));

        mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_MANAGE"))
                        .contentType("application/json")
                        .content(questionJson(subjectId, "Cell structure")))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/v1/subjects/{id}", subjectId)
                        .with(adminJwt("SUBJECT_MANAGE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPENDENCY_EXISTS"));
    }

    @Test
    void managesLearningOutcomesAndRequiresActiveSubjects() throws Exception {
        String subjectId = createSubject("EDU", "Education");
        String outcome = createLearningOutcome(subjectId, "LO-01", "Describe learning");
        String outcomeId = objectMapper.readTree(outcome).path("data").path("id").asText();

        mvc.perform(get("/api/v1/subjects/{subjectId}/learning-outcomes", subjectId)
                        .with(adminJwt("LO_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].code").value("LO-01"));
        mvc.perform(get("/api/v1/learning-outcomes/{id}", outcomeId).with(adminJwt("LO_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level").value("UNDERSTAND"));
        mvc.perform(get("/api/v1/learning-outcomes/{id}", outcomeId).with(adminJwt("SUBJECT_READ")))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/v1/learning-outcomes/{id}", outcomeId)
                        .with(adminJwt("LO_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"title":"Explain learning"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Explain learning"));

        mvc.perform(post("/api/v1/subjects/{subjectId}/learning-outcomes", subjectId)
                        .with(adminJwt("LO_CREATE"))
                        .contentType("application/json")
                        .content(learningOutcomeJson("lo-01", "Duplicate outcome")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_LEARNING_OUTCOME_CODE"));

        mvc.perform(delete("/api/v1/subjects/{id}", subjectId).with(adminJwt("SUBJECT_DELETE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPENDENCY_EXISTS"));

        String inactiveSubjectId = createSubject("INACTIVE", "Inactive subject");
        mvc.perform(patch("/api/v1/subjects/{id}", inactiveSubjectId)
                        .with(adminJwt("SUBJECT_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"isActive":false}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/subjects/{subjectId}/learning-outcomes", inactiveSubjectId)
                        .with(adminJwt("LO_CREATE"))
                        .contentType("application/json")
                        .content(learningOutcomeJson("LO-02", "Inactive subject outcome")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUBJECT_INACTIVE"));

        mvc.perform(delete("/api/v1/learning-outcomes/{id}", outcomeId)
                        .with(adminJwt("LO_DELETE")))
                .andExpect(status().isOk());
    }

    @Test
    void linksQuestionsToMultipleOutcomesAndFiltersByOutcomeAndStatus() throws Exception {
        String subjectId = createSubject("LINK", "Linked outcomes");
        String firstOutcome = createLearningOutcome(subjectId, "LO-A", "First outcome");
        String secondOutcome = createLearningOutcome(subjectId, "LO-B", "Second outcome");
        String firstId = objectMapper.readTree(firstOutcome).path("data").path("id").asText();
        String secondId = objectMapper.readTree(secondOutcome).path("data").path("id").asText();

        String response = mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_CREATE"))
                        .contentType("application/json")
                        .content(questionWithOutcomes(subjectId, firstId, secondId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.learningOutcomeIds.length()").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String questionId = objectMapper.readTree(response).path("data").path("id").asText();

        mvc.perform(delete("/api/v1/learning-outcomes/{id}", firstId)
                        .with(adminJwt("LO_DELETE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPENDENCY_EXISTS"));

        mvc.perform(get("/api/v1/questions")
                        .param("learningOutcomeId", firstId)
                        .param("status", "ACTIVE")
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(questionId));

        mvc.perform(patch("/api/v1/questions/{id}", questionId)
                        .with(adminJwt("QUESTION_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"status":"INACTIVE","learningOutcomeIds":[]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"))
                .andExpect(jsonPath("$.data.learningOutcomeIds.length()").value(0));

        mvc.perform(get("/api/v1/questions")
                        .param("learningOutcomeId", firstId)
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
        mvc.perform(get("/api/v1/questions")
                        .param("status", "INACTIVE")
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/api/v1/questions")
                        .param("status", "ACTIVE")
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));

        mvc.perform(delete("/api/v1/learning-outcomes/{id}", firstId)
                        .with(adminJwt("LO_DELETE")))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsQuestionOutcomeFromAnotherSubjectAndProtectsLecturerScope() throws Exception {
        String subjectId = createSubject("SCOPE-A", "Scope A");
        String otherSubjectId = createSubject("SCOPE-B", "Scope B");
        String foreignOutcome = createLearningOutcome(otherSubjectId, "LO-X", "Foreign outcome");
        String foreignOutcomeId = objectMapper.readTree(foreignOutcome).path("data").path("id").asText();

        mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_CREATE"))
                        .contentType("application/json")
                        .content(questionWithOutcomes(subjectId, foreignOutcomeId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_LEARNING_OUTCOME_SCOPE"));

        UUID lecturerId = UUID.randomUUID();
        String assignedSubjectId = createSubject("LECT", "Lecturer subject");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/subjects/{id}/lecturers/{lecturerId}", assignedSubjectId, lecturerId)
                        .with(adminJwt("SUBJECT_ASSIGN")))
                .andExpect(status().isOk());
        String assignedOutcome = mvc.perform(post(
                                "/api/v1/subjects/{subjectId}/learning-outcomes", assignedSubjectId)
                        .with(lecturerJwt(lecturerId, "LO_CREATE"))
                        .contentType("application/json")
                        .content(learningOutcomeJson("LO-LECT", "Assigned lecturer outcome")))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String assignedOutcomeId = objectMapper.readTree(assignedOutcome).path("data").path("id").asText();

        mvc.perform(get("/api/v1/learning-outcomes/{id}", assignedOutcomeId)
                        .with(lecturerJwt(UUID.randomUUID(), "LO_READ")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/learning-outcomes/{id}", assignedOutcomeId)
                        .with(jwt().jwt(token -> token
                                        .subject(UUID.randomUUID().toString())
                                        .claim("roles", List.of("CANDIDATE")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createsReadsFiltersUpdatesAndDeletesQuestions() throws Exception {
        String subjectId = createSubject("CHEM", "Chemistry");
        String questionId;
        String created = mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_MANAGE"))
                        .contentType("application/json")
                        .content(questionJson(subjectId, "Describe a chemical reaction")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.points").value(2.5))
                .andReturn()
                .getResponse()
                .getContentAsString();
        questionId = objectMapper.readTree(created).path("data").path("id").asText();

        mvc.perform(get("/api/v1/questions")
                        .param("subjectId", subjectId)
                        .param("difficulty", "MEDIUM")
                        .param("keyword", "CHEMICAL")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sortBy", "points")
                        .param("direction", "asc")
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(questionId));

        mvc.perform(get("/api/v1/questions/{id}", questionId).with(adminJwt("QUESTION_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Describe a chemical reaction"));

        mvc.perform(patch("/api/v1/questions/{id}", questionId)
                        .with(adminJwt("QUESTION_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"points":3.0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.points").value(3.0));

        mvc.perform(delete("/api/v1/questions/{id}", questionId).with(adminJwt("QUESTION_MANAGE")))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidQuestionAndEnforcesPermissions() throws Exception {
        mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"subjectId":"%s","content":"bad","questionType":"ESSAY","difficulty":"EASY","points":0}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mvc.perform(post("/api/v1/subjects")
                        .contentType("application/json")
                        .content("""
                                {"code":"X","name":"No token"}
                                """))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/subjects")
                        .with(adminJwt("QUESTION_READ"))
                        .contentType("application/json")
                        .content("""
                                {"code":"X","name":"Wrong permission"}
                                """))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/questions")
                        .param("sortBy", "internalSql")
                        .with(adminJwt("QUESTION_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void exportsGeneratedOpenApiDocument() throws Exception {
        String document = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ORALAI Academic Service API"))
                .andExpect(jsonPath("$.paths['/api/v1/subjects']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/questions']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/subjects/{subjectId}/learning-outcomes']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/learning-outcomes/{id}']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/subjects'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/subjects'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/subjects'].post.responses['400']").exists())
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.errors").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Path output = Path.of("build", "generated", "openapi", "academic-service.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, document);
    }

    @Test
    void lecturerCannotModifyQuestionsOutsideAssignedSubjects() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherLecturerId = UUID.randomUUID();
        String subjectId = createSubject("OWN", "Owned subject");
        String questionResponse = mvc.perform(post("/api/v1/questions")
                        .with(adminJwt("QUESTION_MANAGE"))
                        .contentType("application/json")
                        .content(questionJson(subjectId, "Owned question")))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String questionId = objectMapper.readTree(questionResponse).path("data").path("id").asText();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/subjects/{id}/lecturers/{lecturerId}", subjectId, ownerId)
                        .with(adminJwt("SUBJECT_ASSIGN")))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/v1/questions/{id}", questionId)
                        .with(lecturerJwt(otherLecturerId, "QUESTION_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"content":"Unauthorized change"}
                                """))
                .andExpect(status().isNotFound());

        mvc.perform(patch("/api/v1/questions/{id}", questionId)
                        .with(lecturerJwt(ownerId, "QUESTION_UPDATE"))
                        .contentType("application/json")
                        .content("""
                                {"content":"Authorized change"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Authorized change"));
    }

    private String createSubject(String code, String name) throws Exception {
        String response = mvc.perform(post("/api/v1/subjects")
                        .with(adminJwt("SUBJECT_MANAGE"))
                        .contentType("application/json")
                        .content("""
                                {"code":"%s","name":"%s"}
                                """.formatted(code, name)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode node = objectMapper.readTree(response);
        return node.path("data").path("id").asText();
    }

    private static String questionJson(String subjectId, String content) {
        return """
                {"subjectId":"%s","content":"%s","questionType":"OPEN_ENDED","difficulty":"MEDIUM","points":2.5}
                """.formatted(subjectId, content);
    }

    private String createLearningOutcome(String subjectId, String code, String title) throws Exception {
        return mvc.perform(post("/api/v1/subjects/{subjectId}/learning-outcomes", subjectId)
                        .with(adminJwt("LO_CREATE"))
                        .contentType("application/json")
                        .content(learningOutcomeJson(code, title)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static String learningOutcomeJson(String code, String title) {
        return """
                {"code":"%s","title":"%s","description":"Outcome description","level":"UNDERSTAND"}
                """.formatted(code, title);
    }

    private static String questionWithOutcomes(String subjectId, String... outcomeIds) {
        return """
                {"subjectId":"%s","content":"Question with outcomes","questionType":"OPEN_ENDED","difficulty":"MEDIUM","points":2.5,"learningOutcomeIds":[%s]}
                """.formatted(subjectId, java.util.Arrays.stream(outcomeIds)
                .map(id -> "\"" + id + "\"")
                .collect(java.util.stream.Collectors.joining(",")));
    }

    private static RequestPostProcessor adminJwt(String... permissions) {
        return jwt().jwt(token -> token
                        .subject(UUID.randomUUID().toString())
                        .claim("roles", List.of("ADMIN")))
                .authorities(java.util.Arrays.stream(permissions)
                        .map(SimpleGrantedAuthority::new)
                        .toArray(SimpleGrantedAuthority[]::new));
    }

    private static RequestPostProcessor lecturerJwt(UUID lecturerId, String... permissions) {
        return jwt().jwt(token -> token.subject(lecturerId.toString()).claim("roles", List.of("LECTURER")))
                .authorities(java.util.Arrays.stream(permissions)
                        .map(SimpleGrantedAuthority::new)
                        .toArray(SimpleGrantedAuthority[]::new));
    }
}
