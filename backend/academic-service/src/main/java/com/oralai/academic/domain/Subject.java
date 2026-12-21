package com.oralai.academic.domain;

import java.time.Instant;
import java.util.UUID;

public record Subject(
        UUID id,
        String code,
        String name,
        String description,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        long version) {
}
