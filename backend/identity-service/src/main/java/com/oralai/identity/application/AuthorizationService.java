package com.oralai.identity.application;

import com.oralai.identity.domain.AuthorizationPolicy;
import com.oralai.identity.domain.model.Permission;
import com.oralai.identity.domain.model.PermissionCode;
import com.oralai.identity.domain.model.Role;
import com.oralai.identity.domain.model.RoleCode;
import com.oralai.identity.domain.repository.RoleRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthorizationService {
    private final RoleRepository roles;

    public AuthorizationService(RoleRepository roles) {
        this.roles = roles;
    }

    @Transactional(readOnly = true)
    public List<Role> roles() {
        return roles.findAll();
    }

    @Transactional(readOnly = true)
    public List<Permission> permissions() {
        return roles.findPermissions();
    }

    @Transactional
    public void replacePermissions(String roleCode, Set<String> permissionCodes) {
        RoleCode role = parseRole(roleCode);
        Set<String> approvedCodes = Arrays.stream(PermissionCode.values())
                .map(Enum::name)
                .collect(Collectors.toUnmodifiableSet());
        if (permissionCodes == null || !approvedCodes.containsAll(permissionCodes)) {
            throw new IdentityExceptions.InvalidRequest("Unknown permission code");
        }
        Set<String> permittedForRole = AuthorizationPolicy.defaultsFor(role);
        if (role != RoleCode.ADMIN && !permittedForRole.containsAll(permissionCodes)) {
            throw new IdentityExceptions.InvalidRequest(
                    "The requested permission set exceeds the approved role policy");
        }
        try {
            roles.replacePermissions(role.name(), permissionCodes);
        } catch (IllegalArgumentException exception) {
            throw new IdentityExceptions.InvalidRequest(exception.getMessage());
        }
    }

    private static RoleCode parseRole(String roleCode) {
        try {
            return RoleCode.valueOf(roleCode);
        } catch (IllegalArgumentException exception) {
            throw new IdentityExceptions.NotFound("Role");
        }
    }
}
