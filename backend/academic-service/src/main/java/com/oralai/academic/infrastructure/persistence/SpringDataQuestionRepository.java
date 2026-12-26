package com.oralai.academic.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface SpringDataQuestionRepository
        extends JpaRepository<QuestionJpaEntity, UUID>, JpaSpecificationExecutor<QuestionJpaEntity> {
    boolean existsBySubjectId(UUID subjectId);

    boolean existsByLearningOutcomes_Id(UUID outcomeId);
}
