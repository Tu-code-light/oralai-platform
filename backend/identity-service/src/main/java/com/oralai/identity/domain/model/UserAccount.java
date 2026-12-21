package com.oralai.identity.domain.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserAccount(
        UUID id,
        String fullName,
        String email,
        String passwordHash,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        Set<String> roleCodes,
        Set<String> permissions) {

    public UserAccount {
        roleCodes = Set.copyOf(roleCodes);
        permissions = Set.copyOf(permissions);
    }

    public UserAccount withProfile(String newFullName, String newEmail, Instant now) {
        return new UserAccount(
                id, newFullName, newEmail, passwordHash, active, createdAt, now, roleCodes, permissions);
    }

    public UserAccount withActive(boolean newActive, Instant now) {
        return new UserAccount(
                id, fullName, email, passwordHash, newActive, createdAt, now, roleCodes, permissions);
    }
}
