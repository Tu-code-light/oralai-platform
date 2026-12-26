package com.oralai.academic.application;

import java.util.Set;
import java.util.HashSet;
import java.util.Collection;
import java.util.UUID;

public record ResourceActor(UUID userId, Set<String> roles, boolean serviceIdentity) {
    public ResourceActor {
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean isAdministrator() {
        return hasRole("ADMIN") && userId != null;
    }

    public boolean isLecturer() {
        return hasRole("LECTURER");
    }

    public boolean canReadAllAcademicResources() {
        return isAdministrator() || hasRole("EXAM_OFFICER") || serviceIdentity;
    }

    public static ResourceActor fromClaims(String subject, Object roleClaim, Object tokenTypeClaim) {
        Set<String> roleCodes = new HashSet<>();
        if (roleClaim instanceof Collection<?> values) {
            values.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .forEach(roleCodes::add);
        }
        boolean service = "service".equals(tokenTypeClaim);
        UUID userId = null;
        if (!service && subject != null) {
            try {
                userId = UUID.fromString(subject);
            } catch (IllegalArgumentException ignored) {
                // Invalid user subjects cannot satisfy ownership checks.
            }
        }
        return new ResourceActor(userId, roleCodes, service);
    }
}
