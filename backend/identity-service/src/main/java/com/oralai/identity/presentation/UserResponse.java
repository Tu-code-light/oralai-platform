package com.oralai.identity.presentation;

import com.oralai.identity.domain.model.UserAccount;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String fullName,
        String email,
        boolean active,
        Set<String> roles,
        Instant createdAt,
        Instant updatedAt) {
    public UserResponse {
        roles = Set.copyOf(roles);
    }

    public static UserResponse from(UserAccount user) {
        return new UserResponse(
                user.id(),
                user.fullName(),
                user.email(),
                user.active(),
                user.roleCodes(),
                user.createdAt(),
                user.updatedAt());
    }
}
