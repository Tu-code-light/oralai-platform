package com.oralai.academic.domain;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface LearningOutcomeRepository {
    LearningOutcome save(LearningOutcome outcome);

    Optional<LearningOutcome> findById(UUID id);

    List<LearningOutcome> findAllByIds(Set<UUID> ids);

    PageResult<LearningOutcome> findAllBySubjectId(UUID subjectId, PageQuery query);

    boolean existsBySubjectIdAndCodeIgnoreCase(UUID subjectId, String code);

    boolean existsBySubjectId(UUID subjectId);

    boolean existsQuestionReference(UUID outcomeId);

    void delete(LearningOutcome outcome);
}
