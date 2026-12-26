package com.oralai.identity.infrastructure.persistence.repository;

import com.oralai.identity.infrastructure.persistence.entity.RoleJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleJpaRepository extends JpaRepository<RoleJpaEntity, UUID> {
    @EntityGraph(attributePaths = "permissions")
    List<RoleJpaEntity> findAllByOrderByCodeAsc();

    @EntityGraph(attributePaths = "permissions")
    Optional<RoleJpaEntity> findByCode(String code);

    List<RoleJpaEntity> findAllByCodeIn(Collection<String> codes);
}
