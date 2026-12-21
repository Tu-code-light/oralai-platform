package com.oralai.exam.application;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public record ExamActor(UUID userId, Set<String> roles) {
    public ExamActor {
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean isAdministrator() {
        return hasRole("ADMIN") && userId != null;
    }

    public boolean isExamOfficer() {
        return hasRole("EXAM_OFFICER");
    }

    public boolean isCandidate() {
        return hasRole("CANDIDATE");
    }

    public static ExamActor fromClaims(String subject, Object roleClaim) {
        Set<String> roles = new HashSet<>();
        if (roleClaim instanceof Collection<?> values) {
            values.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .forEach(roles::add);
        }
        UUID userId = null;
        if (subject != null) {
            try {
                userId = UUID.fromString(subject);
            } catch (IllegalArgumentException ignored) {
                // Invalid user subjects cannot satisfy ownership checks.
            }
        }
        return new ExamActor(userId, roles);
    }
}
