package com.oralai.academic.domain;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface QuestionRepository {
    Question save(Question question);

    Optional<Question> findById(UUID id);

    PageResult<Question> search(
            UUID subjectId,
            Difficulty difficulty,
            QuestionType questionType,
            QuestionStatus status,
            UUID learningOutcomeId,
            String keyword,
            Set<UUID> allowedSubjectIds,
            PageQuery query);

    boolean existsBySubjectId(UUID subjectId);

    void delete(Question question);
}
