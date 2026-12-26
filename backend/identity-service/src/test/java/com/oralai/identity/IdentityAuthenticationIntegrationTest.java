package com.oralai.identity;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.oralai.identity.application.UserService;
import com.oralai.identity.domain.model.UserAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class IdentityAuthenticationIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:17.12-alpine");

    private static final Path KEY_DIRECTORY;
    private static final String PRIVATE_KEY_PATH;
    private static final String PUBLIC_KEY_PATH;

    static {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            KEY_DIRECTORY = Files.createTempDirectory("oralai-identity-it-");
            Path privateKey = KEY_DIRECTORY.resolve("private.pem");
            Path publicKey = KEY_DIRECTORY.resolve("public.pem");
            Files.writeString(privateKey, pem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
            Files.writeString(publicKey, pem("PUBLIC KEY", keyPair.getPublic().getEncoded()));
            PRIVATE_KEY_PATH = privateKey.toString();
            PUBLIC_KEY_PATH = publicKey.toString();
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService users;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("oralai.jwt.key-id", () -> "integration-key");
        registry.add("oralai.jwt.private-key-path", () -> PRIVATE_KEY_PATH);
        registry.add("oralai.jwt.public-key-path", () -> PUBLIC_KEY_PATH);
        registry.add("oralai.service-clients.clients.academic-service.secret", () -> "integration-secret");
        registry.add("oralai.service-clients.clients.exam-service.secret", () -> "exam-integration-secret");
    }

    @BeforeEach
    void clearUserData() {
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");
    }

    @AfterAll
    static void deleteGeneratedKeys() throws Exception {
        Files.deleteIfExists(Path.of(PRIVATE_KEY_PATH));
        Files.deleteIfExists(Path.of(PUBLIC_KEY_PATH));
        Files.deleteIfExists(KEY_DIRECTORY);
    }

    @Test
    void migratesIdentitySchemaAndReturnsOnlySafeCurrentUserFields() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        MvcResult login = login(candidate.email(), "correct-password");
        String accessToken = json(login).path("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(candidate.id().toString()))
                .andExpect(jsonPath("$.email").value(candidate.email()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        Integer tokenTableCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'refresh_tokens'",
                Integer.class);
        org.junit.jupiter.api.Assertions.assertEquals(1, tokenTableCount);
    }

    @Test
    void publishesOnlyPublicVerificationKeys() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].kid").value("integration-key"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void exportsGeneratedOpenApiDocument() throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ORALAI Identity Service API"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['401']").exists())
                .andExpect(jsonPath("$.components.schemas.IdentityProblem.properties.detail").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Path output = Path.of("build", "generated", "openapi", "identity-service.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, document);
    }

    @Test
    void refreshRotationDetectsReuseAndRevokesTheReplacementToken() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        String originalRefreshToken = json(login(candidate.email(), "correct-password"))
                .path("refreshToken")
                .asText();
        MvcResult rotation = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new RefreshRequest(originalRefreshToken))))
                .andExpect(status().isOk())
                .andReturn();
        String replacementRefreshToken = json(rotation).path("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new RefreshRequest(originalRefreshToken))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new RefreshRequest(replacementRefreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshReuseRevokesOnlyTheReplayedTokenFamily() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        String firstFamilyToken = json(login(candidate.email(), "correct-password"))
                .path("refreshToken")
                .asText();
        String independentFamilyToken = json(login(candidate.email(), "correct-password"))
                .path("refreshToken")
                .asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new RefreshRequest(firstFamilyToken))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new RefreshRequest(firstFamilyToken))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new RefreshRequest(independentFamilyToken))))
                .andExpect(status().isOk());
    }

    @Test
    void repeatedInvalidLoginsLockAccountAndSuccessfulLoginResetsFailures() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        for (int attempt = 0; attempt < 4; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(
                                    new LoginRequest(candidate.email(), "wrong-password"))))
                    .andExpect(status().isUnauthorized());
        }

        login(candidate.email(), "correct-password");
        Integer failures = jdbc.queryForObject(
                "SELECT failed_login_attempts FROM users WHERE id = ?",
                Integer.class,
                candidate.id());
        org.junit.jupiter.api.Assertions.assertEquals(0, failures);

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(
                                    new LoginRequest(candidate.email(), "wrong-password"))))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new LoginRequest(candidate.email(), "correct-password"))))
                .andExpect(status().isUnauthorized());
        Integer lockedAttempts = jdbc.queryForObject(
                "SELECT failed_login_attempts FROM users WHERE id = ?",
                Integer.class,
                candidate.id());
        Instant lockedUntil = jdbc.queryForObject(
                "SELECT locked_until FROM users WHERE id = ?",
                Instant.class,
                candidate.id());
        org.junit.jupiter.api.Assertions.assertEquals(5, lockedAttempts);
        org.junit.jupiter.api.Assertions.assertTrue(lockedUntil.isAfter(Instant.now()));
    }

    @Test
    void logoutRevokesRefreshTokenAndCandidateCannotReadUserDirectory() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        JsonNode session = json(login(candidate.email(), "correct-password"));
        String refreshToken = session.path("refreshToken").asText();
        String accessToken = session.path("accessToken").asText();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new RefreshRequest(refreshToken))))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new RefreshRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorCanReadUsersButCandidateCannotAndServiceCredentialsAreRestricted() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        UserAccount administrator = createUser("ADMIN");
        String candidateToken = json(login(candidate.email(), "correct-password"))
                .path("accessToken")
                .asText();
        String adminToken = json(login(administrator.email(), "correct-password"))
                .path("accessToken")
                .asText();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/roles/CANDIDATE/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PermissionsRequest(Set.of("USER_MANAGE")))))
                .andExpect(status().isBadRequest());

        String validCredentials = Base64.getEncoder().encodeToString(
                "academic-service:integration-secret".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/api/v1/auth/service-token")
                        .header("Authorization", "Basic " + validCredentials))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.accessToken").exists())
                        .andExpect(jsonPath("$.tokenType").value("Bearer"));
        String invalidCredentials = Base64.getEncoder().encodeToString(
                "academic-service:wrong-secret".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/api/v1/auth/service-token")
                        .header("Authorization", "Basic " + invalidCredentials))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdministratorCannotEscalateRolesThroughUserPayloads() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        String createToken = signedTokenWithAuthorities(
                candidate.id(), Set.of("CANDIDATE"), Set.of("USER_CREATE"));
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + createToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Attempted Admin","email":"attempted-admin@example.com","password":"long-password-123","roles":["ADMIN"]}
                                """))
                .andExpect(status().isBadRequest());

        String roleToken = signedTokenWithAuthorities(
                candidate.id(), Set.of("CANDIDATE"), Set.of("ROLE_MANAGE"));
        mockMvc.perform(put("/api/v1/users/{id}/roles", candidate.id())
                        .header("Authorization", "Bearer " + roleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roles":["EXAM_OFFICER"]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void examServiceCredentialReceivesOnlyAcademicSubjectReadGrant() throws Exception {
        String credentials = Base64.getEncoder().encodeToString(
                "exam-service:exam-integration-secret".getBytes(StandardCharsets.UTF_8));
        String accessToken = json(mockMvc.perform(post("/api/v1/auth/service-token")
                        .header("Authorization", "Basic " + credentials))
                .andExpect(status().isOk())
                .andReturn())
                .path("accessToken")
                .asString();
        String payload = new String(
                Base64.getUrlDecoder().decode(accessToken.split("\\.")[1]),
                StandardCharsets.UTF_8);
        JsonNode claims = objectMapper.readTree(payload);
        org.junit.jupiter.api.Assertions.assertEquals(
                "academic-service", claims.path("aud").asString());
        org.junit.jupiter.api.Assertions.assertEquals(
                "SUBJECT_READ", claims.path("permissions").get(0).asString());
        org.junit.jupiter.api.Assertions.assertEquals(1, claims.path("permissions").size());
    }

    @Test
    void invalidPasswordDoesNotRevealWhetherTheAccountExists() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new LoginRequest(candidate.email(), "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(containsString("Invalid credentials")));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new LoginRequest("missing@example.com", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(containsString("Invalid credentials")));
    }

    @Test
    void protectedEndpointRejectsInvalidSignatureIssuerAudienceAndExpiration() throws Exception {
        UserAccount candidate = createUser("CANDIDATE");
        String validToken = json(login(candidate.email(), "correct-password"))
                .path("accessToken")
                .asText();
        String[] parts = validToken.split("\\.");
        String changedSignature = (parts[2].charAt(0) == 'A' ? "B" : "A") + parts[2].substring(1);
        String invalidSignature = parts[0] + "." + parts[1] + "." + changedSignature;

        assertUnauthorized(invalidSignature);
        assertUnauthorized("eyJhbGciOiJub25lIn0.eyJzdWIiOiJ1c2VyIn0.");
        assertUnauthorized(signedToken("https://wrong-issuer.example", "oralai-api", Instant.now().plusSeconds(60)));
        assertUnauthorized(signedToken("http://localhost:8081", "other-api", Instant.now().plusSeconds(60)));
        assertUnauthorized(signedToken("http://localhost:8081", "oralai-api", Instant.now().minusSeconds(300)));
    }

    private UserAccount createUser(String role) {
        return users.create(
                "Integration User",
                "user-" + UUID.randomUUID() + "@example.com",
                "correct-password",
                Set.of(role),
                true);
    }

    private MvcResult login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private void assertUnauthorized(String token) throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String signedToken(String issuer, String audience, Instant expiresAt) {
        Instant now = Instant.now();
        Instant issuedAt = expiresAt.isBefore(now) ? expiresAt.minusSeconds(30) : now.minusSeconds(30);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(UUID.randomUUID().toString())
                .audience(java.util.List.of(audience))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId("integration-key")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String signedTokenWithAuthorities(UUID subject, Set<String> roles, Set<String> permissions) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("http://localhost:8081")
                .subject(subject.toString())
                .audience(java.util.List.of("oralai-api"))
                .issuedAt(now.minusSeconds(30))
                .expiresAt(now.plusSeconds(300))
                .id(UUID.randomUUID().toString())
                .claim("roles", roles)
                .claim("permissions", permissions)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId("integration-key")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String pem(String label, byte[] encoded) {
        return "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded)
                + "\n-----END " + label + "-----\n";
    }

    private record LoginRequest(String email, String password) {
    }

    private record RefreshRequest(String refreshToken) {
    }

    private record PermissionsRequest(Set<String> permissions) {
    }
}
