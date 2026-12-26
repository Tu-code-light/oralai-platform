package com.oralai.identity.infrastructure.persistence.entity;

import com.oralai.identity.domain.model.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserJpaEntity {
    @Id
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<RoleJpaEntity> roles = new HashSet<>();

    protected UserJpaEntity() {
    }

    public static UserJpaEntity create(
            UserAccount account, Set<RoleJpaEntity> assignedRoles) {
        UserJpaEntity entity = new UserJpaEntity();
        entity.id = account.id();
        entity.createdAt = account.createdAt();
        entity.updateFrom(account, assignedRoles);
        return entity;
    }

    public void updateFrom(UserAccount account, Set<RoleJpaEntity> assignedRoles) {
        fullName = account.fullName();
        email = account.email();
        passwordHash = account.passwordHash();
        active = account.active();
        updatedAt = account.updatedAt();
        roles.clear();
        roles.addAll(assignedRoles);
    }

    public UserAccount toDomain() {
        Set<String> roleCodes = new HashSet<>();
        Set<String> permissionCodes = new HashSet<>();
        for (RoleJpaEntity role : roles) {
            roleCodes.add(role.getCode());
            for (PermissionJpaEntity permission : role.getPermissions()) {
                permissionCodes.add(permission.getCode());
            }
        }
        return new UserAccount(
                id,
                fullName,
                email,
                passwordHash,
                active,
                createdAt,
                updatedAt,
                roleCodes,
                permissionCodes);
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public Set<RoleJpaEntity> getRoles() {
        return Set.copyOf(roles);
    }
}
