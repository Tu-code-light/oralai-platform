package com.oralai.gateway;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
class GatewayRoutingIntegrationTest {
    private static final AtomicReference<ForwardedRequest> LAST_REQUEST = new AtomicReference<>();
    private static HttpServer backend;
    private static HttpServer jwksServer;
    private static KeyPair signingKey;

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void serviceUrls(DynamicPropertyRegistry registry) {
        try {
            backend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            backend.createContext("/", exchange -> {
                LAST_REQUEST.set(new ForwardedRequest(
                        exchange.getRequestMethod(),
                        exchange.getRequestURI().toString(),
                        exchange.getRequestHeaders().getFirst("Authorization"),
                        exchange.getRequestHeaders().getFirst("X-Correlation-ID")));
                byte[] body = "{\"routed\":true}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            backend.start();
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            signingKey = generator.generateKeyPair();
            jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            RSAKey publicKey = new RSAKey.Builder((RSAPublicKey) signingKey.getPublic())
                    .keyID("gateway-test-key")
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
            byte[] jwks = new JWKSet(publicKey).toString().getBytes(StandardCharsets.UTF_8);
            jwksServer.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                exchange.getResponseBody().write(jwks);
                exchange.close();
            });
            jwksServer.start();
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Could not start Gateway test backend", exception);
        }
        String baseUrl = "http://127.0.0.1:" + backend.getAddress().getPort();
        registry.add("IDENTITY_SERVICE_BASE_URL", () -> baseUrl);
        registry.add("ACADEMIC_SERVICE_BASE_URL", () -> baseUrl);
        registry.add("EXAM_SERVICE_BASE_URL", () -> baseUrl);
        registry.add("oralai.security.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/jwks");
    }

    @AfterAll
    static void stopBackend() {
        if (backend != null) {
            backend.stop(0);
        }
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @BeforeEach
    void clearCapturedRequest() {
        LAST_REQUEST.set(null);
    }

    @Test
    void routesPublicIdentityCallsAndForwardsCorrelationId() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{}")
                        .header("X-Correlation-ID", "op5-test-123"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "op5-test-123"));

        ForwardedRequest forwarded = LAST_REQUEST.get();
        org.junit.jupiter.api.Assertions.assertNotNull(forwarded);
        org.junit.jupiter.api.Assertions.assertEquals("POST", forwarded.method());
        org.junit.jupiter.api.Assertions.assertEquals("/api/v1/auth/login", forwarded.path());
        org.junit.jupiter.api.Assertions.assertEquals("op5-test-123", forwarded.correlationId());
    }

    @Test
    void routesProtectedBusinessCallsAndForwardsAuthorization() throws Exception {
        String accessToken = createAccessToken();
        mvc.perform(get("/api/v1/subjects/6b20df76-e1f2-4c45-87b4-40f695dfbf24")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        ForwardedRequest forwarded = LAST_REQUEST.get();
        org.junit.jupiter.api.Assertions.assertNotNull(forwarded);
        org.junit.jupiter.api.Assertions.assertEquals(
                "Bearer " + accessToken, forwarded.authorization());
        org.junit.jupiter.api.Assertions.assertNotNull(forwarded.correlationId());

        mvc.perform(get("/api/v1/learning-outcomes/6b20df76-e1f2-4c45-87b4-40f695dfbf24")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(
                "/api/v1/learning-outcomes/6b20df76-e1f2-4c45-87b4-40f695dfbf24",
                LAST_REQUEST.get().path());
    }

    @Test
    void handlesCorsAndUnknownRoutes() throws Exception {
        mvc.perform(options("/api/v1/subjects")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/v1/exam-sessions/6b20df76-e1f2-4c45-87b4-40f695dfbf24/candidates/6b20df76-e1f2-4c45-87b4-40f695dfbf24")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "PUT"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/unknown").with(jwt()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rateLimitsRepeatedLoginRequestsByRemoteAddress() throws Exception {
        RequestPostProcessor clientAddress = request -> {
            request.setRemoteAddr("192.0.2.42");
            return request;
        };
        for (int attempt = 0; attempt < 10; attempt++) {
            mvc.perform(post("/api/v1/auth/login")
                            .with(clientAddress)
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(post("/api/v1/auth/login")
                        .with(clientAddress)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }

    private record ForwardedRequest(String method, String path, String authorization, String correlationId) {}

    private static String createAccessToken() throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("http://localhost:8081")
                .subject(UUID.randomUUID().toString())
                .audience("oralai-api")
                .issueTime(Date.from(now.minusSeconds(1)))
                .expirationTime(Date.from(now.plusSeconds(60)))
                .jwtID(UUID.randomUUID().toString())
                .claim("permissions", List.of("SUBJECT_READ"))
                .build();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("gateway-test-key").build(), claims);
        token.sign(new RSASSASigner((RSAPrivateKey) signingKey.getPrivate()));
        return token.serialize();
    }
}
