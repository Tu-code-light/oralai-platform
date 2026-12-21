package com.oralai.identity.infrastructure.persistence.repository;

import com.oralai.identity.infrastructure.persistence.entity.UserJpaEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, UUID> {
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<UserJpaEntity> findByEmailIgnoreCase(String email);

    @Override
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<UserJpaEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Page<UserJpaEntity> findAll(Pageable pageable);

    boolean existsByEmailIgnoreCase(String email);

    @Query(value = """
            select exists (
                select 1 from users
                where id = :userId and locked_until > :now
            )
            """, nativeQuery = true)
    boolean isLoginLocked(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying
    @Query(value = """
            update users
            set failed_login_attempts =
                    case when locked_until is not null and locked_until <= :now
                         then 1 else failed_login_attempts + 1 end,
                locked_until =
                    case when (case when locked_until is not null and locked_until <= :now
                                    then 1 else failed_login_attempts + 1 end) >= :maxAttempts
                         then cast(:lockUntil as timestamptz)
                         else cast(null as timestamptz) end
            where id = :userId
              and (locked_until is null or locked_until <= :now)
            """, nativeQuery = true)
    int recordFailedLogin(
            @Param("userId") UUID userId,
            @Param("maxAttempts") int maxAttempts,
            @Param("now") Instant now,
            @Param("lockUntil") Instant lockUntil);

    @Modifying
    @Query("""
            update UserJpaEntity user
            set user.failedLoginAttempts = 0, user.lockedUntil = null
            where user.id = :userId
            """)
    int clearFailedLogins(@Param("userId") UUID userId);
}
