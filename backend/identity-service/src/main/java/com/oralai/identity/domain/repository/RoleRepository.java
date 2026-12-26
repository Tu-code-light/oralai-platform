package com.oralai.identity.domain.repository;

import com.oralai.identity.domain.model.Permission;
import com.oralai.identity.domain.model.Role;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RoleRepository {
    List<Role> findAll();

    Optional<Role> findByCode(String code);

    List<Permission> findPermissions();

    void replacePermissions(String roleCode, Set<String> permissionCodes);
}
