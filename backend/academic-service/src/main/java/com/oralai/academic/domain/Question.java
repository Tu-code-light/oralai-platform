package com.oralai.academic.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record Question(
        UUID id,
        UUID subjectId,
        String content,
        QuestionType questionType,
        Difficulty difficulty,
        BigDecimal points,
        Instant createdAt,
        Instant updatedAt,
        long version,
        QuestionStatus status,
        Set<UUID> learningOutcomeIds) {
    public Question(
            UUID id, UUID subjectId, String content, QuestionType questionType, Difficulty difficulty,
            BigDecimal points, Instant createdAt, Instant updatedAt, long version) {
        this(id, subjectId, content, questionType, difficulty, points, createdAt, updatedAt,
                version, QuestionStatus.ACTIVE, Set.of());
    }
}
