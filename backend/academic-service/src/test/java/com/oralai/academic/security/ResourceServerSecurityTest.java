package com.oralai.academic.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class ResourceServerSecurityTest {
    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("academic_security_test")
            .withUsername("academic")
            .withPassword("academic");

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("oralai.security.jwt.jwk-set-uri", () -> "http://localhost:18181/jwks");
    }

    @Test
    void requiresPermissionAndDeniesUnsupportedApiPaths() throws Exception {
        mockMvc.perform(get("/api/v1/subjects/6b20df76-e1f2-4c45-87b4-40f695dfbf24"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/subjects/6b20df76-e1f2-4c45-87b4-40f695dfbf24")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SUBJECT_READ"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/subjects")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SUBJECT_READ"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/unknown").with(jwt()))
                .andExpect(status().isForbidden());
    }
}
