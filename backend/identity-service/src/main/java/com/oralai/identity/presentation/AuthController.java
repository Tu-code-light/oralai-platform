package com.oralai.identity.presentation;

import com.oralai.identity.application.AuthService;
import com.oralai.identity.application.AuthSession;
import com.oralai.identity.application.IdentityExceptions;
import com.oralai.identity.application.IssuedAccessToken;
import com.oralai.identity.domain.model.UserAccount;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthSession login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @PostMapping("/refresh")
    public AuthSession refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    @PostMapping("/service-token")
    @SecurityRequirement(name = "service-client")
    public ServiceTokenResponse serviceToken(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        String[] credentials = parseBasicAuthorization(authorization);
        IssuedAccessToken issued = authService.issueServiceToken(credentials[0], credentials[1]);
        return new ServiceTokenResponse(issued.value(), "Bearer", issued.expiresInSeconds());
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearer-jwt")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        UserAccount user = authService.currentUser(UUID.fromString(jwt.getSubject()));
        return UserResponse.from(user);
    }

    private static String[] parseBasicAuthorization(String authorization) {
        if (authorization == null || !authorization.startsWith("Basic ")) {
            throw new IdentityExceptions.InvalidCredentials();
        }
        try {
            String decoded = new String(
                    Base64.getDecoder().decode(authorization.substring(6)), StandardCharsets.UTF_8);
            int separator = decoded.indexOf(':');
            if (separator <= 0) {
                throw new IllegalArgumentException("Invalid basic credentials");
            }
            return new String[] {decoded.substring(0, separator), decoded.substring(separator + 1)};
        } catch (IllegalArgumentException exception) {
            throw new IdentityExceptions.InvalidCredentials();
        }
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 72) String password) {
    }

    public record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {
    }
}
