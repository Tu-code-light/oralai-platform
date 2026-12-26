package com.oralai.exam.presentation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record ExamSessionRequest(
        @NotNull UUID subjectId,
        @NotBlank @Size(max = 200) String title,
        @NotNull Instant startTime,
        @NotNull Instant endTime,
        @NotNull @Positive Integer durationMinutes) {
}
