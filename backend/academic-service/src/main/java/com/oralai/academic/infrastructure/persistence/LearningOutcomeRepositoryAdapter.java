package com.oralai.academic.infrastructure.persistence;

import com.oralai.academic.domain.LearningOutcome;
import com.oralai.academic.domain.LearningOutcomeRepository;
import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class LearningOutcomeRepositoryAdapter implements LearningOutcomeRepository {
    private final SpringDataLearningOutcomeRepository repository;
    private final SpringDataQuestionRepository questions;

    LearningOutcomeRepositoryAdapter(
            SpringDataLearningOutcomeRepository repository,
            SpringDataQuestionRepository questions) {
        this.repository = repository;
        this.questions = questions;
    }

    @Override
    @Transactional
    public LearningOutcome save(LearningOutcome outcome) {
        LearningOutcomeJpaEntity entity = repository.findById(outcome.id()).orElse(null);
        if (entity == null) {
            entity = new LearningOutcomeJpaEntity(
                    outcome.id(), outcome.subjectId(), outcome.code(), outcome.title(), outcome.description(),
                    outcome.level(), outcome.active(), outcome.createdAt(), outcome.updatedAt());
        } else if (entity.getVersion() != outcome.version()) {
            throw new ObjectOptimisticLockingFailureException(LearningOutcomeJpaEntity.class, outcome.id());
        }
        entity.update(outcome.code(), outcome.title(), outcome.description(),
                outcome.level(), outcome.active(), outcome.updatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<LearningOutcome> findById(UUID id) {
        return repository.findById(id).map(LearningOutcomeRepositoryAdapter::toDomain);
    }

    @Override
    public List<LearningOutcome> findAllByIds(Set<UUID> ids) {
        return repository.findAllById(ids).stream().map(LearningOutcomeRepositoryAdapter::toDomain).toList();
    }

    @Override
    public PageResult<LearningOutcome> findAllBySubjectId(UUID subjectId, PageQuery query) {
        var page = repository.findAll(
                (root, criteria, builder) -> builder.equal(root.get("subjectId"), subjectId),
                PageRequest.of(query.page(), query.size(),
                        Sort.by(query.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, query.sortBy())));
        return new PageResult<>(
                page.getContent().stream().map(LearningOutcomeRepositoryAdapter::toDomain).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.isFirst(), page.isLast());
    }

    @Override
    public boolean existsBySubjectIdAndCodeIgnoreCase(UUID subjectId, String code) {
        return repository.existsBySubjectIdAndCodeIgnoreCase(subjectId, code);
    }

    @Override
    public boolean existsBySubjectId(UUID subjectId) {
        return repository.existsBySubjectId(subjectId);
    }

    @Override
    public boolean existsQuestionReference(UUID outcomeId) {
        return questions.existsByLearningOutcomes_Id(outcomeId);
    }

    @Override
    public void delete(LearningOutcome outcome) {
        repository.deleteById(outcome.id());
    }

    private static LearningOutcome toDomain(LearningOutcomeJpaEntity entity) {
        return new LearningOutcome(
                entity.getId(), entity.getSubjectId(), entity.getCode(), entity.getTitle(),
                entity.getDescription(), entity.getLevel(), entity.isActive(),
                entity.getCreatedAt(), entity.getUpdatedAt(), entity.getVersion());
    }
}
