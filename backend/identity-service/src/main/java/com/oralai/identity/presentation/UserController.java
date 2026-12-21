package com.oralai.identity.presentation;

import com.oralai.identity.application.UserService;
import com.oralai.identity.domain.model.UserAccount;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearer-jwt")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('USER_CREATE') or hasAuthority('USER_MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(users.create(
                request.fullName(), request.email(), request.password(), request.roles(), isAdministrator(jwt)));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public List<UserResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return users.list(page, size).stream().map(UserResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public UserResponse get(@PathVariable UUID id) {
        return UserResponse.from(users.get(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE') or hasAuthority('USER_MANAGE')")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request) {
        return UserResponse.from(users.update(id, request.fullName(), request.email()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('USER_DISABLE') or hasAuthority('USER_MANAGE')")
    public UserResponse setStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(users.setActive(id, request.active(), UUID.fromString(jwt.getSubject())));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('ROLE_MANAGE')")
    public UserResponse assignRoles(
            @PathVariable UUID id,
            @Valid @RequestBody RolesRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(users.assignRoles(
                id, request.roles(), UUID.fromString(jwt.getSubject()), isAdministrator(jwt)));
    }

    private static boolean isAdministrator(Jwt jwt) {
        Object roleClaim = jwt.getClaims().get("roles");
        return roleClaim instanceof java.util.Collection<?> roles && roles.contains("ADMIN");
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            Set<@NotBlank String> roles) {
    }

    public record UpdateUserRequest(
            @Size(max = 200) String fullName,
            @Email @Size(max = 320) String email) {
    }

    public record StatusRequest(boolean active) {
    }

    public record RolesRequest(Set<@NotBlank String> roles) {
    }
}
