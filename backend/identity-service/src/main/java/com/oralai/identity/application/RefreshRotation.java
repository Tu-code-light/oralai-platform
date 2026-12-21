package com.oralai.identity.application;

public record RefreshRotation(Status status, AuthSession session) {
    public enum Status {
        ROTATED,
        INVALID,
        REUSE_DETECTED
    }

    public static RefreshRotation rotated(AuthSession session) {
        return new RefreshRotation(Status.ROTATED, session);
    }

    public static RefreshRotation invalid() {
        return new RefreshRotation(Status.INVALID, null);
    }

    public static RefreshRotation reuseDetected() {
        return new RefreshRotation(Status.REUSE_DETECTED, null);
    }
}
