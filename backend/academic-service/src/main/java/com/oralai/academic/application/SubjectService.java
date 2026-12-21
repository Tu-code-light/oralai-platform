package com.oralai.academic.application;

import com.oralai.academic.domain.DuplicateSubjectCodeException;
import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import com.oralai.academic.domain.QuestionRepository;
import com.oralai.academic.domain.LearningOutcomeRepository;
import com.oralai.academic.domain.SubjectHasLearningOutcomesException;
import com.oralai.academic.domain.Subject;
import com.oralai.academic.domain.SubjectAccessDeniedException;
import com.oralai.academic.domain.SubjectHasQuestionsException;
import com.oralai.academic.domain.SubjectNotFoundException;
import com.oralai.academic.domain.SubjectRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubjectService {
    private static final Set<String> SORT_FIELDS = Set.of("code", "name", "createdAt", "updatedAt");

    private final SubjectRepository subjects;
    private final QuestionRepository questions;
    private final LearningOutcomeRepository learningOutcomes;
    private final Clock clock;

    public SubjectService(
            SubjectRepository subjects, QuestionRepository questions,
            LearningOutcomeRepository learningOutcomes, Clock clock) {
        this.subjects = subjects;
        this.questions = questions;
        this.learningOutcomes = learningOutcomes;
        this.clock = clock;
    }

    @Transactional
    public Subject create(String code, String name, String description, boolean active, ResourceActor actor) {
        if (actor == null
                || !(actor.isAdministrator()
                        || actor.isLecturer() && actor.userId() != null)) {
            throw new SubjectAccessDeniedException();
        }
        String normalizedCode = normalizeCode(code);
        if (subjects.existsByCodeIgnoreCase(normalizedCode)) {
            throw new DuplicateSubjectCodeException(normalizedCode);
        }
        Instant now = clock.instant();
        Subject created = subjects.save(new Subject(
                UUID.randomUUID(), normalizedCode, name.trim(), description, active, now, now, 0));
        if (actor.isLecturer()) {
            subjects.assignLecturer(created.id(), actor.userId(), actor.userId());
        }
        return created;
    }

    @Transactional(readOnly = true)
    public PageResult<Subject> list(
            int page, int size, String sortBy, String direction, ResourceActor actor) {
        PageQuery query = pageQuery(page, size, sortBy, direction, "code");
        if (actor != null && actor.canReadAllAcademicResources()) {
            return subjects.findAll(query);
        }
        if (actor != null && actor.isLecturer() && actor.userId() != null) {
            return subjects.findAllForLecturer(actor.userId(), query);
        }
        return emptyPage(page, size);
    }

    @Transactional(readOnly = true)
    public Subject get(UUID id, ResourceActor actor) {
        Subject subject = find(id);
        requireReadScope(subject.id(), actor);
        return subject;
    }

    @Transactional
    public Subject update(
            UUID id, String code, String name, String description, Boolean active, ResourceActor actor) {
        requireManageScope(id, actor);
        Subject current = find(id);
        String normalizedCode = code == null ? current.code() : normalizeCode(code);
        if (!normalizedCode.equalsIgnoreCase(current.code()) && subjects.existsByCodeIgnoreCase(normalizedCode)) {
            throw new DuplicateSubjectCodeException(normalizedCode);
        }
        Subject updated = new Subject(
                current.id(),
                normalizedCode,
                name == null ? current.name() : name.trim(),
                description == null ? current.description() : description,
                active == null ? current.active() : active,
                current.createdAt(),
                clock.instant(),
                current.version());
        return subjects.save(updated);
    }

    @Transactional
    public void delete(UUID id, ResourceActor actor) {
        requireManageScope(id, actor);
        Subject subject = find(id);
        if (questions.existsBySubjectId(id)) {
            throw new SubjectHasQuestionsException(id);
        }
        if (learningOutcomes.existsBySubjectId(id)) {
            throw new SubjectHasLearningOutcomesException(id);
        }
        subjects.delete(subject);
    }

    @Transactional
    public void assignLecturer(UUID subjectId, UUID lecturerId, ResourceActor actor) {
        if (actor == null || !actor.isAdministrator() || actor.userId() == null) {
            throw new SubjectAccessDeniedException();
        }
        find(subjectId);
        subjects.assignLecturer(subjectId, lecturerId, actor.userId());
    }

    private void requireReadScope(UUID subjectId, ResourceActor actor) {
        if (actor != null && actor.canReadAllAcademicResources()) {
            return;
        }
        if (actor == null
                || !actor.isLecturer()
                || actor.userId() == null
                || !subjects.isLecturerAssigned(subjectId, actor.userId())) {
            throw new SubjectNotFoundException(subjectId);
        }
    }

    private void requireManageScope(UUID subjectId, ResourceActor actor) {
        if (actor != null && actor.isAdministrator()) {
            return;
        }
        if (actor == null
                || !actor.isLecturer()
                || actor.userId() == null
                || !subjects.isLecturerAssigned(subjectId, actor.userId())) {
            throw new SubjectNotFoundException(subjectId);
        }
    }

    private static PageResult<Subject> emptyPage(int page, int size) {
        return new PageResult<>(List.of(), page, size, 0, 0, page == 0, true);
    }

    private Subject find(UUID id) {
        return subjects.findById(id).orElseThrow(() -> new SubjectNotFoundException(id));
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(java.util.Locale.ROOT);
    }

    static PageQuery pageQuery(int page, int size, String sortBy, String direction, String defaultSort) {
        String field = sortBy == null ? defaultSort : sortBy;
        if (!SORT_FIELDS.contains(field)) {
            throw new IllegalArgumentException("Unsupported subject sort field: " + field);
        }
        if (direction != null && !direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
            throw new IllegalArgumentException("Sort direction must be asc or desc");
        }
        return new PageQuery(page, size, field, "desc".equalsIgnoreCase(direction));
    }
}
