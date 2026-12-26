package com.oralai.identity.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtValidationTest {
    private static final Instant NOW = Instant.now();

    @Test
    void acceptsValidIssuerAudienceAndRequiredClaims() {
        var result = JwtValidation.validators("https://identity.example", "oralai-api")
                .validate(jwt("https://identity.example", List.of("oralai-api"), NOW.plusSeconds(60), true));

        assertFalse(result.hasErrors());
    }

    @Test
    void rejectsWrongIssuerAndAudience() {
        var wrongIssuer = JwtValidation.validators("https://identity.example", "oralai-api")
                .validate(jwt("https://untrusted.example", List.of("oralai-api"), NOW.plusSeconds(60), true));
        var wrongAudience = JwtValidation.validators("https://identity.example", "oralai-api")
                .validate(jwt("https://identity.example", List.of("other-api"), NOW.plusSeconds(60), true));

        assertTrue(wrongIssuer.hasErrors());
        assertTrue(wrongAudience.hasErrors());
    }

    @Test
    void rejectsExpiredTokensAndMissingRequiredClaims() {
        var expired = JwtValidation.validators("https://identity.example", "oralai-api")
                .validate(jwt("https://identity.example", List.of("oralai-api"), NOW.minusSeconds(180), true));
        var missingClaim = JwtValidation.validators("https://identity.example", "oralai-api")
                .validate(jwt("https://identity.example", List.of("oralai-api"), NOW.plusSeconds(60), false));

        assertTrue(expired.hasErrors());
        assertTrue(missingClaim.hasErrors());
    }

    private static Jwt jwt(String issuer, List<String> audiences, Instant expiresAt, boolean withId) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject("user-123")
                .audience(audiences)
                .issuedAt(NOW.minusSeconds(300))
                .expiresAt(expiresAt);
        if (withId) {
            builder.claim("jti", "token-123");
        }
        return builder.build();
    }
}
