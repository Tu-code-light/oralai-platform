package com.oralai.identity.application;

import com.oralai.identity.domain.model.RefreshToken;
import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.domain.repository.RefreshTokenRepository;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.security.JwtProperties;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom;
    private final SecurityAuditLogger audit;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokens,
            UserRepository users,
            JwtProperties properties,
            Clock clock,
            SecurityAuditLogger audit) {
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
        this.audit = audit;
        this.secureRandom = new SecureRandom();
    }

    @Transactional
    public String issueFor(UserAccount user) {
        return issueFor(user, UUID.randomUUID());
    }

    private String issueFor(UserAccount user, UUID familyId) {
        Instant now = clock.instant();
        String rawToken = createRandomToken();
        refreshTokens.save(new RefreshToken(
                UUID.randomUUID(),
                user.id(),
                familyId,
                hash(rawToken),
                now.plus(properties.refreshTokenTtl()),
                now,
                null));
        return rawToken;
    }

    @Transactional
    public RefreshRotation rotate(String rawToken, TokenService tokenService) {
        if (rawToken == null || rawToken.isBlank()) {
            audit.record("AUTH_REFRESH", null, null, "FAILURE");
            return RefreshRotation.invalid();
        }
        Instant now = clock.instant();
        Optional<RefreshToken> stored = refreshTokens.findByHashForUpdate(hash(rawToken));
        if (stored.isEmpty()) {
            audit.record("AUTH_REFRESH", null, null, "FAILURE");
            return RefreshRotation.invalid();
        }

        RefreshToken current = stored.get();
        if (current.isRevoked()) {
            refreshTokens.revokeAllActiveForFamily(current.familyId(), now);
            audit.record("AUTH_REFRESH_REUSE", current.userId(), null, "REVOKED_FAMILY");
            return RefreshRotation.reuseDetected();
        }
        if (current.isExpiredAt(now)) {
            refreshTokens.save(current.revokeAt(now));
            audit.record("AUTH_REFRESH", current.userId(), null, "EXPIRED");
            return RefreshRotation.invalid();
        }

        Optional<UserAccount> account = users.findById(current.userId());
        if (account.isEmpty() || !account.get().active()) {
            refreshTokens.revokeAllActiveForUser(current.userId(), now);
            refreshTokens.save(current.revokeAt(now));
            audit.record("AUTH_REFRESH", current.userId(), null, "DISABLED");
            return RefreshRotation.invalid();
        }

        refreshTokens.save(current.revokeAt(now));
        String nextRefreshToken = issueFor(account.get(), current.familyId());
        IssuedAccessToken accessToken = tokenService.issueUserToken(account.get());
        audit.record("AUTH_REFRESH", current.userId(), null, "SUCCESS");
        return RefreshRotation.rotated(new AuthSession(
                accessToken.value(),
                nextRefreshToken,
                "Bearer",
                accessToken.expiresInSeconds(),
                account.get().id()));
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            audit.record("AUTH_LOGOUT", null, null, "FAILURE");
            return;
        }
        Instant now = clock.instant();
        Optional<RefreshToken> token = refreshTokens.findByHashForUpdate(hash(rawToken));
        if (token.isPresent() && !token.get().isRevoked()) {
            refreshTokens.save(token.get().revokeAt(now));
            audit.record("AUTH_LOGOUT", token.get().userId(), null, "SUCCESS");
        } else {
            audit.record("AUTH_LOGOUT", token.map(RefreshToken::userId).orElse(null), null, "NO_ACTIVE_TOKEN");
        }
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        refreshTokens.revokeAllActiveForUser(userId, clock.instant());
    }

    private String createRandomToken() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }
}
