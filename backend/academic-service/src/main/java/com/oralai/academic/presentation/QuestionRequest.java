package com.oralai.academic.presentation;

import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.QuestionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record QuestionRequest(
        @NotNull UUID subjectId,
        @NotBlank @Size(max = 10000) String content,
        @NotNull QuestionType questionType,
        @NotNull Difficulty difficulty,
        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal points,
        Set<@NotNull UUID> learningOutcomeIds) {
}
