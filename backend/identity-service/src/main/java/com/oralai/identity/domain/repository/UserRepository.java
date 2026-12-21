package com.oralai.identity.domain.repository;

import com.oralai.identity.domain.model.UserAccount;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface UserRepository {
    Optional<UserAccount> findById(UUID id);

    Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    UserAccount save(UserAccount account);

    List<UserAccount> findAll(int page, int size);

    void replaceRoles(UUID userId, Set<String> roleCodes);

    boolean isLoginLocked(UUID userId, Instant now);

    void recordFailedLogin(UUID userId, int maxAttempts, Instant now, Instant lockUntil);

    void clearFailedLogins(UUID userId);
}
