package com.oralai.exam.domain;

import java.time.Instant;
import java.util.UUID;

public record ExamSession(
        UUID id,
        UUID subjectId,
        String title,
        Instant startTime,
        Instant endTime,
        int durationMinutes,
        ExamStatus status,
        Instant createdAt,
        Instant updatedAt,
        long version,
        UUID createdBy) {
}
