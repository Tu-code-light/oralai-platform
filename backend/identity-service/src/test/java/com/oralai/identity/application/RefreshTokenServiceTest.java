package com.oralai.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.oralai.identity.domain.model.RefreshToken;
import com.oralai.identity.domain.repository.RefreshTokenRepository;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.security.JwtProperties;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private RefreshTokenRepository refreshTokens;

    @Mock
    private UserRepository users;

    @Mock
    private TokenService accessTokens;

    @Mock
    private SecurityAuditLogger audit;

    @Test
    void expiredRefreshTokenIsRevokedAndRejected() {
        UUID userId = UUID.randomUUID();
        RefreshToken expired = new RefreshToken(
                UUID.randomUUID(),
                userId,
                UUID.randomUUID(),
                "stored-sha256-hash",
                NOW.minusSeconds(1),
                NOW.minus(Duration.ofDays(1)),
                null);
        when(refreshTokens.findByHashForUpdate(anyString())).thenReturn(Optional.of(expired));
        RefreshTokenService service = new RefreshTokenService(
                refreshTokens,
                users,
                new JwtProperties(
                        "issuer",
                        "audience",
                        "test-key",
                        "private.pem",
                        "public.pem",
                        "",
                        Duration.ofMinutes(10),
                        Duration.ofDays(30)),
                Clock.fixed(NOW, ZoneOffset.UTC),
                audit);

        RefreshRotation result = service.rotate("expired-raw-token", accessTokens);

        assertEquals(RefreshRotation.Status.INVALID, result.status());
        verify(refreshTokens).save(argThat(token -> token.isRevoked() && token.revokedAt().equals(NOW)));
    }
}
