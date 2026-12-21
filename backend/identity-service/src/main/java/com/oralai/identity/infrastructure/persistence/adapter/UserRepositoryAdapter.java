package com.oralai.identity.infrastructure.persistence.adapter;

import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.persistence.entity.RoleJpaEntity;
import com.oralai.identity.infrastructure.persistence.entity.UserJpaEntity;
import com.oralai.identity.infrastructure.persistence.repository.RoleJpaRepository;
import com.oralai.identity.infrastructure.persistence.repository.UserJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class UserRepositoryAdapter implements UserRepository {
    private final UserJpaRepository users;
    private final RoleJpaRepository roles;

    public UserRepositoryAdapter(UserJpaRepository users, RoleJpaRepository roles) {
        this.users = users;
        this.roles = roles;
    }

    @Override
    public java.util.Optional<UserAccount> findById(UUID id) {
        return users.findById(id).map(UserJpaEntity::toDomain);
    }

    @Override
    public java.util.Optional<UserAccount> findByEmail(String email) {
        return users.findByEmailIgnoreCase(email).map(UserJpaEntity::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return users.existsByEmailIgnoreCase(email);
    }

    @Override
    @Transactional
    public UserAccount save(UserAccount account) {
        Set<RoleJpaEntity> assignedRoles = resolveRoles(account.roleCodes());
        UserJpaEntity entity = users.findById(account.id())
                .map(existing -> {
                    existing.updateFrom(account, assignedRoles);
                    return existing;
                })
                .orElseGet(() -> UserJpaEntity.create(account, assignedRoles));
        return users.save(entity).toDomain();
    }

    @Override
    public List<UserAccount> findAll(int page, int size) {
        return users.findAll(PageRequest.of(page, size)).stream()
                .map(UserJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void replaceRoles(UUID userId, Set<String> roleCodes) {
        UserJpaEntity existing = users.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        UserAccount current = existing.toDomain();
        UserAccount updated = new UserAccount(
                current.id(),
                current.fullName(),
                current.email(),
                current.passwordHash(),
                current.active(),
                current.createdAt(),
                current.updatedAt(),
                roleCodes,
                current.permissions());
        existing.updateFrom(updated, resolveRoles(roleCodes));
        users.save(existing);
    }

    @Override
    public boolean isLoginLocked(UUID userId, Instant now) {
        return users.isLoginLocked(userId, now);
    }

    @Override
    @Transactional
    public void recordFailedLogin(UUID userId, int maxAttempts, Instant now, Instant lockUntil) {
        users.recordFailedLogin(userId, maxAttempts, now, lockUntil);
    }

    @Override
    @Transactional
    public void clearFailedLogins(UUID userId) {
        users.clearFailedLogins(userId);
    }

    private Set<RoleJpaEntity> resolveRoles(Set<String> roleCodes) {
        List<RoleJpaEntity> found = roles.findAllByCodeIn(roleCodes);
        if (found.size() != roleCodes.size()) {
            Set<String> foundCodes = found.stream().map(RoleJpaEntity::getCode).collect(Collectors.toSet());
            Set<String> missingCodes = roleCodes.stream()
                    .filter(code -> !foundCodes.contains(code))
                    .collect(Collectors.toSet());
            throw new IllegalArgumentException("Unknown role codes: " + String.join(",", missingCodes));
        }
        return Set.copyOf(found);
    }
}
