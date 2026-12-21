package com.oralai.identity.application;

import java.util.UUID;

public record AuthSession(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UUID userId) {
}
