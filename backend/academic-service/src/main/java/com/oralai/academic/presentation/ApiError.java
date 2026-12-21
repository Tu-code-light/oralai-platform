package com.oralai.academic.presentation;

import java.time.Instant;
import java.util.List;

public record ApiError(
        boolean success, String message, String code, List<FieldError> errors, Instant timestamp) {
    public record FieldError(String field, String message) {}
}
