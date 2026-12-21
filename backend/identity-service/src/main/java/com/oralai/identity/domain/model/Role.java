package com.oralai.identity.domain.model;

import java.util.Set;
import java.util.UUID;

public record Role(UUID id, String code, String name, Set<String> permissions) {
    public Role {
        permissions = Set.copyOf(permissions);
    }
}
