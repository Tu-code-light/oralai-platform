package com.oralai.academic.domain;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface SubjectRepository {
    Subject save(Subject subject);

    Optional<Subject> findById(UUID id);

    PageResult<Subject> findAll(PageQuery query);

    PageResult<Subject> findAllForLecturer(UUID lecturerId, PageQuery query);

    List<UUID> findAssignedSubjectIds(UUID lecturerId);

    boolean isLecturerAssigned(UUID subjectId, UUID lecturerId);

    void assignLecturer(UUID subjectId, UUID lecturerId, UUID assignedBy);

    boolean existsByCodeIgnoreCase(String code);

    void delete(Subject subject);
}
