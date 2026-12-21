package com.oralai.identity.application;

import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.security.ServiceClientsProperties;
import com.oralai.identity.infrastructure.security.AuthAttemptProperties;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordService passwords;
    private final TokenService tokens;
    private final RefreshTokenService refreshTokens;
    private final ServiceClientsProperties serviceClients;
    private final AuthAttemptProperties authAttempts;
    private final Clock clock;
    private final SecurityAuditLogger audit;

    public AuthService(
            UserRepository users,
            PasswordService passwords,
            TokenService tokens,
            RefreshTokenService refreshTokens,
            ServiceClientsProperties serviceClients,
            AuthAttemptProperties authAttempts,
            Clock clock,
            SecurityAuditLogger audit) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
        this.serviceClients = serviceClients;
        this.authAttempts = authAttempts;
        this.clock = clock;
        this.audit = audit;
    }

    public AuthSession login(String email, String rawPassword) {
        if (!passwords.isSupportedLength(rawPassword)) {
            passwords.performDummyVerification(rawPassword);
            audit.record("AUTH_LOGIN", null, null, "FAILURE");
            throw new IdentityExceptions.InvalidCredentials();
        }
        Optional<UserAccount> account = users.findByEmail(email.trim());
        if (account.isEmpty()) {
            passwords.performDummyVerification(rawPassword);
            audit.record("AUTH_LOGIN", null, null, "FAILURE");
            throw new IdentityExceptions.InvalidCredentials();
        }
        UserAccount user = account.get();
        Instant now = clock.instant();
        if (users.isLoginLocked(user.id(), now)) {
            passwords.performDummyVerification(rawPassword);
            audit.record("AUTH_LOGIN", user.id(), null, "LOCKED");
            throw new IdentityExceptions.InvalidCredentials();
        }
        if (!passwords.matches(rawPassword, user.passwordHash())) {
            users.recordFailedLogin(
                    user.id(),
                    authAttempts.maxFailedAttempts(),
                    now,
                    now.plus(authAttempts.lockDuration()));
            audit.record("AUTH_LOGIN", user.id(), null, "FAILURE");
            throw new IdentityExceptions.InvalidCredentials();
        }
        if (!user.active()) {
            audit.record("AUTH_LOGIN", user.id(), null, "DISABLED");
            throw new IdentityExceptions.InvalidCredentials();
        }
        users.clearFailedLogins(user.id());
        AuthSession session = createSession(user);
        audit.record("AUTH_LOGIN", user.id(), null, "SUCCESS");
        return session;
    }

    public AuthSession refresh(String rawRefreshToken) {
        RefreshRotation rotation = refreshTokens.rotate(rawRefreshToken, tokens);
        if (rotation.status() != RefreshRotation.Status.ROTATED) {
            throw new IdentityExceptions.InvalidCredentials();
        }
        return rotation.session();
    }

    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    public UserAccount currentUser(UUID userId) {
        return users.findById(userId)
                .filter(UserAccount::active)
                .orElseThrow(() -> new IdentityExceptions.NotFound("User"));
    }

    public IssuedAccessToken issueServiceToken(String clientId, String secret) {
        ServiceClientsProperties.ServiceClient client = serviceClients.clients().get(clientId);
        if (client == null
                || client.secret() == null
                || client.secret().isBlank()
                || secret == null
                || !MessageDigest.isEqual(
                        client.secret().getBytes(StandardCharsets.UTF_8),
                        secret.getBytes(StandardCharsets.UTF_8))) {
            throw new IdentityExceptions.InvalidCredentials();
        }
        return tokens.issueServiceToken(clientId, client.audience(), client.permissions());
    }

    private AuthSession createSession(UserAccount user) {
        IssuedAccessToken accessToken = tokens.issueUserToken(user);
        String refreshToken = refreshTokens.issueFor(user);
        return new AuthSession(
                accessToken.value(),
                refreshToken,
                "Bearer",
                accessToken.expiresInSeconds(),
                user.id());
    }
}
