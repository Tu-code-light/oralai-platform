package com.oralai.identity.presentation;

import com.oralai.identity.application.AuthorizationService;
import com.oralai.identity.domain.model.Permission;
import com.oralai.identity.domain.model.Role;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearer-jwt")
public class AuthorizationController {
    private final AuthorizationService authorization;
    private final SecurityAuditLogger audit;

    public AuthorizationController(AuthorizationService authorization, SecurityAuditLogger audit) {
        this.authorization = authorization;
        this.audit = audit;
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public List<Role> roles() {
        return authorization.roles();
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public List<Permission> permissions() {
        return authorization.permissions();
    }

    @PutMapping("/roles/{roleCode}/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public void replacePermissions(
            @PathVariable String roleCode,
            @Valid @RequestBody RolePermissionsRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        authorization.replacePermissions(roleCode, request.permissions());
        audit.record(
                "ROLE_PERMISSIONS_CHANGED",
                UUID.fromString(jwt.getSubject()),
                roleCode,
                "SUCCESS");
    }

    public record RolePermissionsRequest(Set<@NotBlank String> permissions) {
    }
}
