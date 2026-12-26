package com.oralai.academic.presentation;

import com.oralai.academic.domain.Subject;
import java.time.Instant;
import java.util.UUID;

public record SubjectResponse(
        UUID id, String code, String name, String description, boolean isActive,
        Instant createdAt, Instant updatedAt) {
    public static SubjectResponse from(Subject subject) {
        return new SubjectResponse(
                subject.id(), subject.code(), subject.name(), subject.description(),
                subject.active(), subject.createdAt(), subject.updatedAt());
    }
}
