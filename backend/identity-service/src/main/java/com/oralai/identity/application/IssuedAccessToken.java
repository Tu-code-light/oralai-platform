package com.oralai.identity.application;

public record IssuedAccessToken(String value, long expiresInSeconds) {
}
