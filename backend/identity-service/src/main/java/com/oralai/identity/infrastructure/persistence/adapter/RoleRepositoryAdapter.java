package com.oralai.identity.infrastructure.persistence.adapter;

import com.oralai.identity.domain.model.Permission;
import com.oralai.identity.domain.model.Role;
import com.oralai.identity.domain.repository.RoleRepository;
import com.oralai.identity.infrastructure.persistence.entity.PermissionJpaEntity;
import com.oralai.identity.infrastructure.persistence.entity.RoleJpaEntity;
import com.oralai.identity.infrastructure.persistence.repository.PermissionJpaRepository;
import com.oralai.identity.infrastructure.persistence.repository.RoleJpaRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class RoleRepositoryAdapter implements RoleRepository {
    private final RoleJpaRepository roles;
    private final PermissionJpaRepository permissions;

    public RoleRepositoryAdapter(RoleJpaRepository roles, PermissionJpaRepository permissions) {
        this.roles = roles;
        this.permissions = permissions;
    }

    @Override
    public List<Role> findAll() {
        return roles.findAllByOrderByCodeAsc().stream().map(this::toDomain).toList();
    }

    @Override
    public java.util.Optional<Role> findByCode(String code) {
        return roles.findByCode(code).map(this::toDomain);
    }

    @Override
    public List<Permission> findPermissions() {
        return permissions.findAllByOrderByCodeAsc().stream()
                .map(permission -> new Permission(
                        permission.getId(), permission.getCode(), permission.getDescription()))
                .toList();
    }

    @Override
    @Transactional
    public void replacePermissions(String roleCode, Set<String> permissionCodes) {
        RoleJpaEntity role = roles.findByCode(roleCode)
                .orElseThrow(() -> new IllegalArgumentException("Role not found"));
        List<PermissionJpaEntity> found = permissions.findAllByCodeIn(permissionCodes);
        if (found.size() != permissionCodes.size()) {
            Set<String> foundCodes = found.stream()
                    .map(PermissionJpaEntity::getCode)
                    .collect(Collectors.toSet());
            Set<String> missingCodes = permissionCodes.stream()
                    .filter(code -> !foundCodes.contains(code))
                    .collect(Collectors.toSet());
            throw new IllegalArgumentException("Unknown permission codes: " + String.join(",", missingCodes));
        }
        role.replacePermissions(Set.copyOf(found));
        roles.save(role);
    }

    private Role toDomain(RoleJpaEntity entity) {
        return new Role(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getPermissions().stream()
                        .map(PermissionJpaEntity::getCode)
                        .collect(Collectors.toUnmodifiableSet()));
    }
}
