package com.oralai.exam.presentation;

import com.oralai.exam.domain.ExamStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record PatchExamSessionRequest(
        UUID subjectId,
        @Pattern(regexp = ".*\\S.*") @Size(max = 200) String title,
        Instant startTime,
        Instant endTime,
        @Positive Integer durationMinutes,
        ExamStatus status) {
    public boolean isEmpty() {
        return subjectId == null && title == null && startTime == null && endTime == null
                && durationMinutes == null && status == null;
    }
}
