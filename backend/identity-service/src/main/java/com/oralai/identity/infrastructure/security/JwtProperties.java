package com.oralai.identity.infrastructure.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "oralai.jwt")
public record JwtProperties(
        String issuer,
        String userAudience,
        String keyId,
        String privateKeyPath,
        String publicKeyPath,
        String previousPublicJwksPath,
        Duration accessTokenTtl,
        Duration refreshTokenTtl) {
}
