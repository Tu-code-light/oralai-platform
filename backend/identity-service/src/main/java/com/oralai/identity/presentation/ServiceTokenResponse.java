package com.oralai.identity.presentation;

public record ServiceTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn) {
}
