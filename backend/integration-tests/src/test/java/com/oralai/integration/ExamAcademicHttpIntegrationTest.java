package com.oralai.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.oralai.academic.AcademicServiceApplication;
import com.oralai.exam.ExamServiceApplication;
import com.oralai.exam.infrastructure.ServiceTokenProvider;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ExamAcademicHttpIntegrationTest {
    private static final String ISSUER = "https://identity.integration.test";
    private static final tools.jackson.databind.ObjectMapper JSON = JsonMapper.builder().build();

    @Container
    static final PostgreSQLContainer<?> ACADEMIC_DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("academic_integration")
            .withUsername("academic")
            .withPassword("academic");

    @Container
    static final PostgreSQLContainer<?> EXAM_DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("exam_integration")
            .withUsername("exam")
            .withPassword("exam");

    private static KeyPair signingKey;
    private static HttpServer jwksServer;
    private static ConfigurableApplicationContext academicContext;
    private static ConfigurableApplicationContext examContext;
    private static String academicBaseUrl;
    private static String serviceToken;
    private static String subjectId;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @BeforeAll
    static void startServices() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        signingKey = generator.generateKeyPair();
        startJwksServer();
        serviceToken = createToken(
                "service:exam-service", "academic-service", List.of("SUBJECT_READ"), List.of());

        academicContext = new SpringApplicationBuilder(AcademicServiceApplication.class)
                .properties("spring.application.name=academic-integration")
                .run(serviceProperties(ACADEMIC_DATABASE, "0", "academic-service"));
        int academicPort = ((org.springframework.boot.web.server.context.WebServerApplicationContext) academicContext)
                .getWebServer()
                .getPort();
        academicBaseUrl = "http://127.0.0.1:" + academicPort;

        examContext = new SpringApplicationBuilder(ExamServiceApplication.class, ExamTestConfiguration.class)
                .properties("spring.application.name=exam-integration")
                .run(serviceProperties(
                        EXAM_DATABASE,
                        "0",
                        "exam-service",
                        "--oralai.services.academic-base-url=" + academicBaseUrl));
    }

    @AfterAll
    static void stopServices() {
        if (examContext != null) {
            examContext.close();
        }
        if (academicContext != null) {
            academicContext.close();
        }
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @Test
    @Order(1)
    void examServiceValidatesAnExistingSubjectOverRealHttp() throws Exception {
        HttpResponse<String> subject = HTTP.send(
                HttpRequest.newBuilder(URI.create(academicBaseUrl + "/api/v1/subjects"))
                        .header("Authorization", "Bearer " + createToken(
                                UUID.randomUUID().toString(),
                                "oralai-api",
                                List.of("SUBJECT_MANAGE"),
                                List.of("LECTURER")))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"code\":\"BIO-1\",\"name\":\"Biology\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, subject.statusCode(), subject.body());
        subjectId = JSON.readTree(subject.body()).path("data").path("id").asString();

        HttpResponse<String> exam = createExam(subjectId);
        assertEquals(201, exam.statusCode(), exam.body());
        org.junit.jupiter.api.Assertions.assertTrue(exam.body().contains("\"status\":\"DRAFT\""));
    }

    @Test
    @Order(2)
    void mapsAcademicSubjectNotFoundOverRealHttp() throws Exception {
        HttpResponse<String> response = createExam(UUID.randomUUID().toString());
        assertEquals(400, response.statusCode(), response.body());
        org.junit.jupiter.api.Assertions.assertTrue(response.body().contains("\"code\":\"INVALID_SUBJECT\""));
    }

    @Test
    @Order(3)
    void mapsAcademicServiceUnavailable() throws Exception {
        academicContext.close();
        academicContext = null;
        HttpResponse<String> response = createExam(subjectId);
        assertEquals(503, response.statusCode(), response.body());
        org.junit.jupiter.api.Assertions.assertTrue(
                response.body().contains("\"code\":\"ACADEMIC_SERVICE_UNAVAILABLE\""));
    }

    private static HttpResponse<String> createExam(String subjectId) throws Exception {
        return HTTP.send(
                HttpRequest.newBuilder(URI.create(
                                "http://127.0.0.1:"
                                        + ((org.springframework.boot.web.server.context.WebServerApplicationContext) examContext)
                                                .getWebServer()
                                                .getPort()
                                        + "/api/v1/exam-sessions"))
                        .header("Authorization", "Bearer " + createToken(
                                UUID.randomUUID().toString(),
                                "exam-service",
                                List.of("EXAM_MANAGE"),
                                List.of("EXAM_OFFICER")))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"subjectId":"%s","title":"Final examination","startTime":"2030-01-02T10:00:00Z","endTime":"2030-01-02T11:00:00Z","durationMinutes":60}
                                """.formatted(subjectId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static void startJwksServer() throws Exception {
        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        RSAKey publicKey = new RSAKey.Builder((RSAPublicKey) signingKey.getPublic())
                .keyID("integration-key")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        byte[] response = new JWKSet(publicKey).toString().getBytes(StandardCharsets.UTF_8);
        jwksServer.createContext("/jwks", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        jwksServer.start();
    }

    private static String createToken(
            String subject, String audience, List<String> permissions, List<String> roles) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(subject)
                .audience(audience)
                .issueTime(Date.from(now.minusSeconds(1)))
                .expirationTime(Date.from(now.plusSeconds(90)))
                .jwtID(UUID.randomUUID().toString())
                .claim("permissions", permissions)
                .claim("roles", roles);
        if (subject.startsWith("service:")) {
            claimsBuilder.claim("token_type", "service");
        }
        JWTClaimsSet claims = claimsBuilder.build();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("integration-key").build(), claims);
        token.sign(new RSASSASigner((RSAPrivateKey) signingKey.getPrivate()));
        return token.serialize();
    }

    private static String[] serviceProperties(
            PostgreSQLContainer<?> database, String port, String audience, String... additionalProperties) {
        String jwksUri = "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/jwks";
        String serviceDirectory = audience.equals("academic-service") ? "academic-service" : "exam-service";
        String migrationLocation = java.nio.file.Path.of(
                        System.getProperty("user.dir"),
                        "..",
                        serviceDirectory,
                        "src",
                        "main",
                        "resources",
                        "db",
                        "migration")
                .toAbsolutePath()
                .normalize()
                .toString()
                .replace('\\', '/');
        String[] common = new String[] {
            "--server.port=" + port,
            "--spring.datasource.url=" + database.getJdbcUrl(),
            "--spring.datasource.username=" + database.getUsername(),
            "--spring.datasource.password=" + database.getPassword(),
            "--spring.flyway.locations=filesystem:" + migrationLocation,
            "--oralai.security.jwt.issuer=" + ISSUER,
            "--oralai.security.jwt.jwk-set-uri=" + jwksUri,
            "--oralai.security.jwt.accepted-audiences=" + audience + ",oralai-api",
            "--oralai.services.identity-base-url=http://127.0.0.1:1",
            "--oralai.services.client-id=exam-service",
            "--oralai.services.client-secret=integration-secret",
            "--oralai.services.connect-timeout=PT2S",
            "--oralai.services.read-timeout=PT3S"
        };
        String[] combined = java.util.Arrays.copyOf(common, common.length + additionalProperties.length);
        System.arraycopy(additionalProperties, 0, combined, common.length, additionalProperties.length);
        return combined;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExamTestConfiguration {
        @Bean
        @Primary
        ServiceTokenProvider integrationServiceTokenProvider() {
            return () -> serviceToken;
        }
    }
}
