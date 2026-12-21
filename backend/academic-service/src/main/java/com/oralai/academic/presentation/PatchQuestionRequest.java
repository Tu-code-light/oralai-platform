package com.oralai.academic.presentation;

import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.QuestionType;
import com.oralai.academic.domain.QuestionStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.Set;

public record PatchQuestionRequest(
        UUID subjectId,
        @Pattern(regexp = ".*\\S.*") @Size(max = 10000) String content,
        QuestionType questionType,
        Difficulty difficulty,
        @DecimalMin(value = "0.00", inclusive = false) BigDecimal points,
        QuestionStatus status,
        Set<@NotNull UUID> learningOutcomeIds) {
    public boolean isEmpty() {
        return subjectId == null && content == null && questionType == null
                && difficulty == null && points == null && status == null && learningOutcomeIds == null;
    }
}
