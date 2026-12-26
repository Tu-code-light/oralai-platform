package com.oralai.submission.security;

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

@SpringBootTest
@AutoConfigureMockMvc
class ResourceServerSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void submissionCreateAndReadRequireTheirRespectivePermissions() throws Exception {
        mockMvc.perform(post("/api/v1/submissions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SUBMISSION_CREATE"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/submissions/123")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SUBMISSION_READ_OWN"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/submissions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SUBMISSION_READ_OWN"))))
                .andExpect(status().isForbidden());
    }
}
