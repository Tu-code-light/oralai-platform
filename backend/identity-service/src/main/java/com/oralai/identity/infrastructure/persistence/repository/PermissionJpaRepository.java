package com.oralai.identity.infrastructure.persistence.repository;

import com.oralai.identity.infrastructure.persistence.entity.PermissionJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionJpaRepository extends JpaRepository<PermissionJpaEntity, UUID> {
    List<PermissionJpaEntity> findAllByOrderByCodeAsc();

    List<PermissionJpaEntity> findAllByCodeIn(Collection<String> codes);
}
