package com.oralai.academic.presentation;

import com.oralai.academic.domain.LearningOutcome;
import java.time.Instant;
import java.util.UUID;

public record LearningOutcomeResponse(
        UUID id,
        UUID subjectId,
        String code,
        String title,
        String description,
        String level,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt) {
    public static LearningOutcomeResponse from(LearningOutcome outcome) {
        return new LearningOutcomeResponse(
                outcome.id(), outcome.subjectId(), outcome.code(), outcome.title(), outcome.description(),
                outcome.level(), outcome.active(), outcome.createdAt(), outcome.updatedAt());
    }
}
