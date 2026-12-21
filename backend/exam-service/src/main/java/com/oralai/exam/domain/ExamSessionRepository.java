package com.oralai.exam.domain;

import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ExamSessionRepository {
    ExamSession save(ExamSession session);

    Optional<ExamSession> findById(UUID id);

    PageResult<ExamSession> findAll(
            UUID subjectId, ExamStatus status, Set<UUID> allowedExamIds, PageQuery query);

    List<UUID> findOfficerExamIds(UUID officerId);

    List<UUID> findCandidateExamIds(UUID candidateId);

    boolean isOfficerAssigned(UUID examSessionId, UUID officerId);

    boolean isCandidateAssigned(UUID examSessionId, UUID candidateId);

    void assignOfficer(UUID examSessionId, UUID officerId, UUID assignedBy);

    void assignCandidate(UUID examSessionId, UUID candidateId, UUID assignedBy);

    void delete(ExamSession session);
}
