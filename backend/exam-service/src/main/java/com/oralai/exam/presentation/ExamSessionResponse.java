package com.oralai.exam.presentation;

import com.oralai.exam.domain.ExamSession;
import com.oralai.exam.domain.ExamStatus;
import java.time.Instant;
import java.util.UUID;

public record ExamSessionResponse(
        UUID id,
        UUID subjectId,
        String title,
        Instant startTime,
        Instant endTime,
        int durationMinutes,
        ExamStatus status,
        Instant createdAt,
        Instant updatedAt) {
    public static ExamSessionResponse from(ExamSession session) {
        return new ExamSessionResponse(
                session.id(), session.subjectId(), session.title(), session.startTime(), session.endTime(),
                session.durationMinutes(), session.status(), session.createdAt(), session.updatedAt());
    }
}
