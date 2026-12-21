package com.oralai.gateway.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ResourceServerSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void requiresAuthenticationForProtectedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/test")).andExpect(status().isUnauthorized());
    }

    @Test
    void permitsAuthenticatedRequestsThroughToGatewayRouting() throws Exception {
        mockMvc.perform(get("/api/v1/test").with(jwt()))
                .andExpect(status().isNotFound());
    }
}
