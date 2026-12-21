package com.oralai.exam.infrastructure.persistence;

import com.oralai.exam.domain.ExamStatus;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface SpringDataExamSessionRepository
        extends JpaRepository<ExamSessionJpaEntity, UUID>, JpaSpecificationExecutor<ExamSessionJpaEntity> {
}
