package com.oralai.identity.domain.repository;

import com.oralai.identity.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {
    Optional<RefreshToken> findByHashForUpdate(String tokenHash);

    RefreshToken save(RefreshToken refreshToken);

    void revokeAllActiveForUser(UUID userId, Instant revokedAt);

    void revokeAllActiveForFamily(UUID familyId, Instant revokedAt);
}
