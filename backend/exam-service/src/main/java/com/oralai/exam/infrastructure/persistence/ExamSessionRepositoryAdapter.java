package com.oralai.exam.infrastructure.persistence;

import com.oralai.exam.domain.ExamSession;
import com.oralai.exam.domain.ExamSessionRepository;
import com.oralai.exam.domain.ExamStatus;
import com.oralai.exam.domain.PageQuery;
import com.oralai.exam.domain.PageResult;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class ExamSessionRepositoryAdapter implements ExamSessionRepository {
    private final SpringDataExamSessionRepository repository;
    private final JdbcTemplate jdbc;

    ExamSessionRepositoryAdapter(SpringDataExamSessionRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public ExamSession save(ExamSession session) {
        ExamSessionJpaEntity entity = repository.findById(session.id()).orElse(null);
        if (entity == null) {
            entity = new ExamSessionJpaEntity(
                        session.id(), session.subjectId(), session.title(), session.startTime(),
                        session.endTime(), session.durationMinutes(), session.status(),
                        session.createdAt(), session.updatedAt(), session.createdBy());
        } else if (entity.getVersion() != session.version()) {
            throw new ObjectOptimisticLockingFailureException(ExamSessionJpaEntity.class, session.id());
        }
        entity.update(session.subjectId(), session.title(), session.startTime(), session.endTime(),
                session.durationMinutes(), session.status(), session.updatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<ExamSession> findById(UUID id) {
        return repository.findById(id).map(ExamSessionRepositoryAdapter::toDomain);
    }

    @Override
    public PageResult<ExamSession> findAll(
            UUID subjectId, ExamStatus status, Set<UUID> allowedExamIds, PageQuery query) {
        var page = repository.findAll(specification(subjectId, status, allowedExamIds), PageRequest.of(
                query.page(),
                query.size(),
                Sort.by(query.descending() ? Sort.Direction.DESC : Sort.Direction.ASC, query.sortBy())));
        return new PageResult<>(
                page.getContent().stream().map(ExamSessionRepositoryAdapter::toDomain).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.isFirst(), page.isLast());
    }

    @Override
    public List<UUID> findOfficerExamIds(UUID officerId) {
        return assignedExamIds("exam_session_officers", "officer_id", officerId);
    }

    @Override
    public List<UUID> findCandidateExamIds(UUID candidateId) {
        return assignedExamIds("exam_session_candidates", "candidate_id", candidateId);
    }

    @Override
    public boolean isOfficerAssigned(UUID examSessionId, UUID officerId) {
        return existsAssignment("exam_session_officers", "officer_id", examSessionId, officerId);
    }

    @Override
    public boolean isCandidateAssigned(UUID examSessionId, UUID candidateId) {
        return existsAssignment("exam_session_candidates", "candidate_id", examSessionId, candidateId);
    }

    @Override
    public void assignOfficer(UUID examSessionId, UUID officerId, UUID assignedBy) {
        repository.flush();
        jdbc.update("""
                INSERT INTO exam_session_officers (exam_session_id, officer_id, assigned_by)
                VALUES (?, ?, ?)
                ON CONFLICT (exam_session_id, officer_id) DO NOTHING
                """, examSessionId, officerId, assignedBy);
    }

    @Override
    public void assignCandidate(UUID examSessionId, UUID candidateId, UUID assignedBy) {
        repository.flush();
        jdbc.update("""
                INSERT INTO exam_session_candidates (exam_session_id, candidate_id, assigned_by)
                VALUES (?, ?, ?)
                ON CONFLICT (exam_session_id, candidate_id) DO NOTHING
                """, examSessionId, candidateId, assignedBy);
    }

    @Override
    public void delete(ExamSession session) {
        repository.deleteById(session.id());
    }

    private List<UUID> assignedExamIds(String table, String userColumn, UUID userId) {
        return jdbc.queryForList(
                "SELECT exam_session_id FROM " + table + " WHERE " + userColumn + " = ?",
                UUID.class,
                userId);
    }

    private boolean existsAssignment(String table, String userColumn, UUID examSessionId, UUID userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE exam_session_id = ? AND " + userColumn + " = ?",
                Integer.class,
                examSessionId,
                userId);
        return count != null && count > 0;
    }

    private static Specification<ExamSessionJpaEntity> specification(
            UUID subjectId, ExamStatus status, Set<UUID> allowedExamIds) {
        return (root, query, builder) -> {
            var predicates = new ArrayList<Predicate>();
            if (allowedExamIds != null) {
                if (allowedExamIds.isEmpty()) {
                    return builder.disjunction();
                }
                predicates.add(root.get("id").in(allowedExamIds));
            }
            if (subjectId != null) {
                predicates.add(builder.equal(root.get("subjectId"), subjectId));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static ExamSession toDomain(ExamSessionJpaEntity entity) {
        return new ExamSession(
                entity.getId(), entity.getSubjectId(), entity.getTitle(), entity.getStartTime(),
                entity.getEndTime(), entity.getDurationMinutes(), entity.getStatus(),
                entity.getCreatedAt(), entity.getUpdatedAt(), entity.getVersion(), entity.getCreatedBy());
    }
}
