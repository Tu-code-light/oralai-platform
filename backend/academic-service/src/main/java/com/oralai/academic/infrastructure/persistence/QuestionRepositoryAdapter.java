package com.oralai.academic.infrastructure.persistence;

import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import com.oralai.academic.domain.Question;
import com.oralai.academic.domain.QuestionRepository;
import com.oralai.academic.domain.QuestionType;
import com.oralai.academic.domain.QuestionStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class QuestionRepositoryAdapter implements QuestionRepository {
    private final SpringDataQuestionRepository repository;
    private final SpringDataLearningOutcomeRepository learningOutcomes;

    QuestionRepositoryAdapter(
            SpringDataQuestionRepository repository,
            SpringDataLearningOutcomeRepository learningOutcomes) {
        this.repository = repository;
        this.learningOutcomes = learningOutcomes;
    }

    @Override
    @Transactional
    public Question save(Question question) {
        QuestionJpaEntity entity = repository.findById(question.id()).orElse(null);
        if (entity == null) {
            entity = new QuestionJpaEntity(
                        question.id(), question.subjectId(), question.content(), question.questionType(),
                        question.difficulty(), question.points(), question.createdAt(), question.updatedAt(),
                        question.status());
        } else if (entity.getVersion() != question.version()) {
            throw new ObjectOptimisticLockingFailureException(QuestionJpaEntity.class, question.id());
        }
        Set<LearningOutcomeJpaEntity> linkedOutcomes = question.learningOutcomeIds().isEmpty()
                ? Set.of()
                : new java.util.HashSet<>(learningOutcomes.findAllById(question.learningOutcomeIds()));
        entity.update(question.subjectId(), question.content(), question.questionType(),
                question.difficulty(), question.points(), question.status(), linkedOutcomes, question.updatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<Question> findById(UUID id) {
        return repository.findById(id).map(QuestionRepositoryAdapter::toDomain);
    }

    @Override
    public PageResult<Question> search(
            UUID subjectId,
            Difficulty difficulty,
            QuestionType questionType,
            QuestionStatus status,
            UUID learningOutcomeId,
            String keyword,
            Set<UUID> allowedSubjectIds,
            PageQuery query) {
        var page = repository.findAll(
                specification(subjectId, difficulty, questionType, status, learningOutcomeId,
                        keyword, allowedSubjectIds), PageRequest.of(
                query.page(),
                query.size(),
                Sort.by(query.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, query.sortBy())));
        return new PageResult<>(
                page.getContent().stream().map(QuestionRepositoryAdapter::toDomain).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.isFirst(), page.isLast());
    }

    @Override
    public boolean existsBySubjectId(UUID subjectId) {
        return repository.existsBySubjectId(subjectId);
    }

    @Override
    public void delete(Question question) {
        repository.deleteById(question.id());
    }

    private static Specification<QuestionJpaEntity> specification(
            UUID subjectId,
            Difficulty difficulty,
            QuestionType questionType,
            QuestionStatus status,
            UUID learningOutcomeId,
            String keyword,
            Set<UUID> allowedSubjectIds) {
        return (root, query, builder) -> {
            var predicates = new ArrayList<Predicate>();
            if (allowedSubjectIds != null) {
                if (allowedSubjectIds.isEmpty()) {
                    return builder.disjunction();
                }
                predicates.add(root.get("subjectId").in(allowedSubjectIds));
            }
            if (subjectId != null) {
                predicates.add(builder.equal(root.get("subjectId"), subjectId));
            }
            if (difficulty != null) {
                predicates.add(builder.equal(root.get("difficulty"), difficulty));
            }
            if (questionType != null) {
                predicates.add(builder.equal(root.get("questionType"), questionType));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (learningOutcomeId != null) {
                predicates.add(builder.equal(
                        root.join("learningOutcomes").get("id"), learningOutcomeId));
                query.distinct(true);
            }
            if (keyword != null && !keyword.isBlank()) {
                predicates.add(builder.like(
                        builder.lower(root.get("content")),
                        "%" + keyword.trim().toLowerCase(java.util.Locale.ROOT) + "%"));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Question toDomain(QuestionJpaEntity entity) {
        return new Question(
                entity.getId(), entity.getSubjectId(), entity.getContent(), entity.getQuestionType(),
                entity.getDifficulty(), entity.getPoints(), entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getVersion(), entity.getStatus(),
                entity.getLearningOutcomes().stream()
                        .map(LearningOutcomeJpaEntity::getId)
                        .collect(java.util.stream.Collectors.toUnmodifiableSet()));
    }
}
