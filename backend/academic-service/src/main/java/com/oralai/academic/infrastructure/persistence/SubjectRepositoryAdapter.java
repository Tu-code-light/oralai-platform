package com.oralai.academic.infrastructure.persistence;

import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import com.oralai.academic.domain.Subject;
import com.oralai.academic.domain.SubjectRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class SubjectRepositoryAdapter implements SubjectRepository {
    private final SpringDataSubjectRepository repository;

    SubjectRepositoryAdapter(SpringDataSubjectRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Subject save(Subject subject) {
        SubjectJpaEntity entity = repository.findById(subject.id()).orElse(null);
        if (entity == null) {
            entity = new SubjectJpaEntity(
                        subject.id(), subject.code(), subject.name(), subject.description(),
                        subject.active(), subject.createdAt(), subject.updatedAt());
        } else if (entity.getVersion() != subject.version()) {
            throw new ObjectOptimisticLockingFailureException(SubjectJpaEntity.class, subject.id());
        }
        entity.update(subject.code(), subject.name(), subject.description(), subject.active(), subject.updatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<Subject> findById(UUID id) {
        return repository.findById(id).map(SubjectRepositoryAdapter::toDomain);
    }

    @Override
    public PageResult<Subject> findAll(PageQuery query) {
        var page = repository.findAll(PageRequest.of(
                query.page(),
                query.size(),
                Sort.by(query.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, query.sortBy())));
        return toPageResult(page);
    }

    @Override
    public PageResult<Subject> findAllForLecturer(UUID lecturerId, PageQuery query) {
        var page = repository.findAllAssignedToLecturer(
                lecturerId,
                PageRequest.of(
                        query.page(),
                        query.size(),
                        Sort.by(query.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, query.sortBy())));
        return toPageResult(page);
    }

    @Override
    public List<UUID> findAssignedSubjectIds(UUID lecturerId) {
        return repository.findAssignedSubjectIds(lecturerId);
    }

    @Override
    public boolean isLecturerAssigned(UUID subjectId, UUID lecturerId) {
        return repository.isLecturerAssigned(subjectId, lecturerId);
    }

    @Override
    @Transactional
    public void assignLecturer(UUID subjectId, UUID lecturerId, UUID assignedBy) {
        repository.assignLecturer(subjectId, lecturerId, assignedBy);
    }

    @Override
    public boolean existsByCodeIgnoreCase(String code) {
        return repository.existsByCodeIgnoreCase(code);
    }

    @Override
    public void delete(Subject subject) {
        repository.deleteById(subject.id());
    }

    private static Subject toDomain(SubjectJpaEntity entity) {
        return new Subject(
                entity.getId(), entity.getCode(), entity.getName(), entity.getDescription(),
                entity.isActive(), entity.getCreatedAt(), entity.getUpdatedAt(), entity.getVersion());
    }

    private static PageResult<Subject> toPageResult(org.springframework.data.domain.Page<SubjectJpaEntity> page) {
        return new PageResult<>(
                page.getContent().stream().map(SubjectRepositoryAdapter::toDomain).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.isFirst(), page.isLast());
    }
}
