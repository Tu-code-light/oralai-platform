package com.oralai.identity.infrastructure.persistence.adapter;

import com.oralai.identity.domain.model.RefreshToken;
import com.oralai.identity.domain.repository.RefreshTokenRepository;
import com.oralai.identity.infrastructure.persistence.entity.RefreshTokenJpaEntity;
import com.oralai.identity.infrastructure.persistence.repository.RefreshTokenJpaRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class RefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private final RefreshTokenJpaRepository tokens;

    public RefreshTokenRepositoryAdapter(RefreshTokenJpaRepository tokens) {
        this.tokens = tokens;
    }

    @Override
    public Optional<RefreshToken> findByHashForUpdate(String tokenHash) {
        return tokens.findByTokenHashForUpdate(tokenHash).map(RefreshTokenJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public RefreshToken save(RefreshToken refreshToken) {
        RefreshTokenJpaEntity entity = tokens.findById(refreshToken.id())
                .map(existing -> {
                    if (refreshToken.revokedAt() != null) {
                        existing.revokeAt(refreshToken.revokedAt());
                    }
                    return existing;
                })
                .orElseGet(() -> RefreshTokenJpaEntity.from(refreshToken));
        return tokens.save(entity).toDomain();
    }

    @Override
    @Transactional
    public void revokeAllActiveForUser(UUID userId, Instant revokedAt) {
        tokens.revokeAllActiveForUser(userId, revokedAt);
    }

    @Override
    @Transactional
    public void revokeAllActiveForFamily(UUID familyId, Instant revokedAt) {
        tokens.revokeAllActiveForFamily(familyId, revokedAt);
    }
}
