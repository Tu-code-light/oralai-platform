package com.oralai.identity.application;

import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository users;
    private final PasswordService passwords;
    private final RefreshTokenService refreshTokens;
    private final Clock clock;
    private final SecurityAuditLogger audit;

    public UserService(
            UserRepository users,
            PasswordService passwords,
            RefreshTokenService refreshTokens,
            Clock clock,
            SecurityAuditLogger audit) {
        this.users = users;
        this.passwords = passwords;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
        this.audit = audit;
    }

    @Transactional
    public UserAccount create(
            String fullName, String email, String rawPassword, Set<String> roleCodes, boolean administrator) {
        Set<String> assignedRoles = roleCodes == null || roleCodes.isEmpty() ? Set.of("CANDIDATE") : roleCodes;
        if (!administrator && assignedRoles.stream().anyMatch(role -> !"CANDIDATE".equals(role))) {
            throw new IdentityExceptions.InvalidRequest("Only administrators may assign non-candidate roles");
        }
        String normalizedEmail = normalizeEmail(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw new IdentityExceptions.DuplicateEmail();
        }
        Instant now = clock.instant();
        UserAccount account = new UserAccount(
                UUID.randomUUID(),
                fullName.trim(),
                normalizedEmail,
                passwords.hash(rawPassword),
                true,
                now,
                now,
                assignedRoles,
                Set.of());
        try {
            return users.save(account);
        } catch (IllegalArgumentException exception) {
            throw new IdentityExceptions.InvalidRequest(exception.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<UserAccount> list(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IdentityExceptions.InvalidRequest("Page must be non-negative and size must be 1-100");
        }
        return users.findAll(page, size);
    }

    @Transactional(readOnly = true)
    public UserAccount get(UUID id) {
        return users.findById(id).orElseThrow(() -> new IdentityExceptions.NotFound("User"));
    }

    @Transactional
    public UserAccount update(UUID id, String fullName, String email) {
        UserAccount existing = get(id);
        if (fullName != null && fullName.isBlank()) {
            throw new IdentityExceptions.InvalidRequest("Full name cannot be blank");
        }
        String normalizedEmail = email == null ? existing.email() : normalizeEmail(email);
        if (!existing.email().equalsIgnoreCase(normalizedEmail)
                && users.existsByEmail(normalizedEmail)) {
            throw new IdentityExceptions.DuplicateEmail();
        }
        return users.save(existing.withProfile(
                fullName == null ? existing.fullName() : fullName.trim(),
                normalizedEmail,
                clock.instant()));
    }

    @Transactional
    public UserAccount setActive(UUID id, boolean active, UUID actorId) {
        UserAccount updated = users.save(get(id).withActive(active, clock.instant()));
        if (!active) {
            refreshTokens.revokeAllForUser(id);
        }
        audit.record("USER_STATUS_CHANGED", actorId, id.toString(), active ? "ACTIVE" : "DISABLED");
        return updated;
    }

    @Transactional
    public UserAccount assignRoles(UUID id, Set<String> roleCodes, UUID actorId, boolean administrator) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new IdentityExceptions.InvalidRequest("At least one role is required");
        }
        if (!administrator && roleCodes.stream().anyMatch(role -> !"CANDIDATE".equals(role))) {
            throw new IdentityExceptions.InvalidRequest("Only administrators may assign non-candidate roles");
        }
        UserAccount existing = get(id);
        try {
            users.replaceRoles(id, roleCodes);
            refreshTokens.revokeAllForUser(id);
            audit.record("USER_ROLES_CHANGED", actorId, id.toString(), "SUCCESS");
            return get(existing.id());
        } catch (IllegalArgumentException exception) {
            throw new IdentityExceptions.InvalidRequest(exception.getMessage());
        }
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IdentityExceptions.InvalidRequest("Email is required");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
