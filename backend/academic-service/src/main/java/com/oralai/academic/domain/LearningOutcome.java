package com.oralai.academic.domain;

import java.time.Instant;
import java.util.UUID;

public record LearningOutcome(
        UUID id,
        UUID subjectId,
        String code,
        String title,
        String description,
        String level,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        long version) {
}
