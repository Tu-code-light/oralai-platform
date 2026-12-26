package com.oralai.academic.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface SpringDataLearningOutcomeRepository extends JpaRepository<LearningOutcomeJpaEntity, UUID>,
        JpaSpecificationExecutor<LearningOutcomeJpaEntity> {
    boolean existsBySubjectIdAndCodeIgnoreCase(UUID subjectId, String code);

    boolean existsBySubjectId(UUID subjectId);

}
