package com.oralai.identity.infrastructure.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "oralai.auth")
public record AuthAttemptProperties(int maxFailedAttempts, Duration lockDuration) {
    public AuthAttemptProperties {
        if (maxFailedAttempts < 1) {
            throw new IllegalArgumentException("max-failed-attempts must be positive");
        }
        if (lockDuration == null || lockDuration.isNegative() || lockDuration.isZero()) {
            throw new IllegalArgumentException("lock-duration must be positive");
        }
    }
}
