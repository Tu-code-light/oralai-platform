package com.oralai.academic.application;

import com.oralai.academic.domain.DuplicateLearningOutcomeCodeException;
import com.oralai.academic.domain.LearningOutcome;
import com.oralai.academic.domain.LearningOutcomeHasQuestionsException;
import com.oralai.academic.domain.LearningOutcomeNotFoundException;
import com.oralai.academic.domain.LearningOutcomeRepository;
import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import com.oralai.academic.domain.SubjectInactiveException;
import com.oralai.academic.domain.SubjectNotFoundException;
import com.oralai.academic.domain.SubjectRepository;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LearningOutcomeService {
    private static final Set<String> SORT_FIELDS =
            Set.of("code", "title", "level", "createdAt", "updatedAt");

    private final LearningOutcomeRepository learningOutcomes;
    private final SubjectRepository subjects;
    private final Clock clock;

    public LearningOutcomeService(
            LearningOutcomeRepository learningOutcomes, SubjectRepository subjects, Clock clock) {
        this.learningOutcomes = learningOutcomes;
        this.subjects = subjects;
        this.clock = clock;
    }

    @Transactional
    public LearningOutcome create(
            UUID subjectId, String code, String title, String description, String level, ResourceActor actor) {
        var subject = subjects.findById(subjectId).orElseThrow(() -> new SubjectNotFoundException(subjectId));
        requireWriteScope(subjectId, actor);
        if (!subject.active()) {
            throw new SubjectInactiveException(subjectId);
        }
        String normalizedCode = normalizeCode(code);
        if (learningOutcomes.existsBySubjectIdAndCodeIgnoreCase(subjectId, normalizedCode)) {
            throw new DuplicateLearningOutcomeCodeException(normalizedCode);
        }
        var now = clock.instant();
        return learningOutcomes.save(new LearningOutcome(
                UUID.randomUUID(), subjectId, normalizedCode, title.trim(), description, level.trim(),
                true, now, now, 0));
    }

    @Transactional(readOnly = true)
    public PageResult<LearningOutcome> list(
            UUID subjectId, int page, int size, String sortBy, String direction, ResourceActor actor) {
        requireSubjectReadScope(subjectId, actor);
        String sort = sortBy == null ? "code" : sortBy;
        if (!SORT_FIELDS.contains(sort)) {
            throw new IllegalArgumentException("Unsupported learning outcome sort field: " + sort);
        }
        if (direction != null && !direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
            throw new IllegalArgumentException("Sort direction must be asc or desc");
        }
        return learningOutcomes.findAllBySubjectId(
                subjectId, new PageQuery(page, size, sort, "desc".equalsIgnoreCase(direction)));
    }

    @Transactional(readOnly = true)
    public LearningOutcome get(UUID id, ResourceActor actor) {
        LearningOutcome outcome = find(id);
        requireSubjectReadScope(outcome.subjectId(), actor);
        return outcome;
    }

    @Transactional
    public LearningOutcome update(
            UUID id, String code, String title, String description, String level, Boolean active,
            ResourceActor actor) {
        LearningOutcome current = find(id);
        requireWriteScope(current.subjectId(), actor);
        String updatedCode = code == null ? current.code() : normalizeCode(code);
        if (!updatedCode.equalsIgnoreCase(current.code())
                && learningOutcomes.existsBySubjectIdAndCodeIgnoreCase(current.subjectId(), updatedCode)) {
            throw new DuplicateLearningOutcomeCodeException(updatedCode);
        }
        return learningOutcomes.save(new LearningOutcome(
                current.id(),
                current.subjectId(),
                updatedCode,
                title == null ? current.title() : title.trim(),
                description == null ? current.description() : description,
                level == null ? current.level() : level.trim(),
                active == null ? current.active() : active,
                current.createdAt(),
                clock.instant(),
                current.version()));
    }

    @Transactional
    public void delete(UUID id, ResourceActor actor) {
        LearningOutcome outcome = find(id);
        requireWriteScope(outcome.subjectId(), actor);
        if (learningOutcomes.existsQuestionReference(id)) {
            throw new LearningOutcomeHasQuestionsException(id);
        }
        learningOutcomes.delete(outcome);
    }

    private LearningOutcome find(UUID id) {
        return learningOutcomes.findById(id).orElseThrow(() -> new LearningOutcomeNotFoundException(id));
    }

    private void requireSubjectReadScope(UUID subjectId, ResourceActor actor) {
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

    private void requireWriteScope(UUID subjectId, ResourceActor actor) {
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

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
