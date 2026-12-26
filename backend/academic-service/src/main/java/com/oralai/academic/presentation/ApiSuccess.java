package com.oralai.academic.presentation;

import java.time.Instant;

public record ApiSuccess<T>(boolean success, String message, T data, Instant timestamp) {
    public static <T> ApiSuccess<T> of(T data) {
        return new ApiSuccess<>(true, "Operation completed successfully", data, Instant.now());
    }
}
