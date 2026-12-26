package com.oralai.academic.presentation;

import com.oralai.academic.domain.Question;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.Set;

public record QuestionResponse(
        UUID id,
        UUID subjectId,
        String content,
        String questionType,
        String difficulty,
        BigDecimal points,
        String status,
        Set<UUID> learningOutcomeIds,
        Instant createdAt,
        Instant updatedAt) {
    public static QuestionResponse from(Question question) {
        return new QuestionResponse(
                question.id(), question.subjectId(), question.content(),
                question.questionType().name(), question.difficulty().name(), question.points(),
                question.status().name(), question.learningOutcomeIds(),
                question.createdAt(), question.updatedAt());
    }
}
