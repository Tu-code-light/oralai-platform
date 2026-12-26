package com.oralai.academic.application;

import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.PageQuery;
import com.oralai.academic.domain.PageResult;
import com.oralai.academic.domain.Question;
import com.oralai.academic.domain.QuestionNotFoundException;
import com.oralai.academic.domain.QuestionRepository;
import com.oralai.academic.domain.QuestionStatus;
import com.oralai.academic.domain.QuestionType;
import com.oralai.academic.domain.LearningOutcomeRepository;
import com.oralai.academic.domain.LearningOutcome;
import com.oralai.academic.domain.LearningOutcomeNotFoundException;
import com.oralai.academic.domain.LearningOutcomeSubjectMismatchException;
import com.oralai.academic.domain.SubjectNotFoundException;
import com.oralai.academic.domain.SubjectRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionService {
    private static final Set<String> SORT_FIELDS =
            Set.of("content", "questionType", "difficulty", "points", "status", "createdAt", "updatedAt");

    private final QuestionRepository questions;
    private final SubjectRepository subjects;
    private final LearningOutcomeRepository learningOutcomes;
    private final Clock clock;

    public QuestionService(
            QuestionRepository questions, SubjectRepository subjects,
            LearningOutcomeRepository learningOutcomes, Clock clock) {
        this.questions = questions;
        this.subjects = subjects;
        this.learningOutcomes = learningOutcomes;
        this.clock = clock;
    }

    @Transactional
    public Question create(
            UUID subjectId,
            String content,
            QuestionType questionType,
            Difficulty difficulty,
            BigDecimal points,
            Set<UUID> learningOutcomeIds,
            ResourceActor actor) {
        requireSubject(subjectId);
        requireWriteScope(subjectId, actor);
        Set<UUID> outcomeIds = learningOutcomeIds == null ? Set.of() : Set.copyOf(learningOutcomeIds);
        requireOutcomesBelongToSubject(subjectId, outcomeIds);
        Instant now = clock.instant();
        return questions.save(new Question(
                UUID.randomUUID(), subjectId, content.trim(), questionType, difficulty, points,
                now, now, 0, QuestionStatus.ACTIVE, outcomeIds));
    }

    @Transactional(readOnly = true)
    public PageResult<Question> list(
            UUID subjectId, Difficulty difficulty, QuestionType questionType,
            QuestionStatus status, UUID learningOutcomeId, String keyword,
            int page, int size, String sortBy, String direction, ResourceActor actor) {
        Set<UUID> allowedSubjects = null;
        if (actor == null || !actor.canReadAllAcademicResources()) {
            if (actor != null && actor.isLecturer() && actor.userId() != null) {
                allowedSubjects = Set.copyOf(subjects.findAssignedSubjectIds(actor.userId()));
            } else {
                allowedSubjects = Set.of();
            }
        }
        return questions.search(
                subjectId, difficulty, questionType, status, learningOutcomeId, keyword,
                allowedSubjects,
                pageQuery(page, size, sortBy, direction));
    }

    @Transactional(readOnly = true)
    public Question get(UUID id, ResourceActor actor) {
        Question question = find(id);
        requireReadScope(question.subjectId(), actor, id);
        return question;
    }

    @Transactional
    public Question update(
            UUID id, UUID subjectId, String content, QuestionType questionType,
            Difficulty difficulty, BigDecimal points, QuestionStatus status,
            Set<UUID> learningOutcomeIds, ResourceActor actor) {
        Question current = find(id);
        requireWriteScope(current.subjectId(), actor);
        UUID updatedSubjectId = subjectId == null ? current.subjectId() : subjectId;
        requireSubject(updatedSubjectId);
        if (!updatedSubjectId.equals(current.subjectId())) {
            requireWriteScope(updatedSubjectId, actor);
        }
        Set<UUID> updatedOutcomeIds = learningOutcomeIds == null
                ? current.learningOutcomeIds()
                : Set.copyOf(learningOutcomeIds);
        requireOutcomesBelongToSubject(updatedSubjectId, updatedOutcomeIds);
        return questions.save(new Question(
                current.id(),
                updatedSubjectId,
                content == null ? current.content() : content.trim(),
                questionType == null ? current.questionType() : questionType,
                difficulty == null ? current.difficulty() : difficulty,
                points == null ? current.points() : points,
                current.createdAt(),
                clock.instant(),
                current.version(),
                status == null ? current.status() : status,
                updatedOutcomeIds));
    }

    @Transactional
    public void delete(UUID id, ResourceActor actor) {
        Question question = find(id);
        requireWriteScope(question.subjectId(), actor);
        questions.delete(question);
    }

    private Question find(UUID id) {
        return questions.findById(id).orElseThrow(() -> new QuestionNotFoundException(id));
    }

    private void requireSubject(UUID id) {
        if (subjects.findById(id).isEmpty()) {
            throw new SubjectNotFoundException(id);
        }
    }

    private void requireOutcomesBelongToSubject(UUID subjectId, Set<UUID> outcomeIds) {
        if (outcomeIds.isEmpty()) {
            return;
        }
        var outcomes = learningOutcomes.findAllByIds(outcomeIds);
        if (outcomes.size() != outcomeIds.size()) {
            var foundIds = outcomes.stream().map(LearningOutcome::id)
                    .collect(java.util.stream.Collectors.toSet());
            outcomeIds.stream().filter(id -> !foundIds.contains(id)).findFirst()
                    .ifPresent(id -> {
                        throw new LearningOutcomeNotFoundException(id);
                    });
        }
        outcomes.stream()
                .filter(outcome -> !outcome.subjectId().equals(subjectId))
                .findFirst()
                .ifPresent(outcome -> {
                    throw new LearningOutcomeSubjectMismatchException(outcome.id(), subjectId);
                });
    }

    private void requireReadScope(UUID subjectId, ResourceActor actor, UUID questionId) {
        if (actor != null && actor.canReadAllAcademicResources()) {
            return;
        }
        if (actor == null
                || !actor.isLecturer()
                || actor.userId() == null
                || !subjects.isLecturerAssigned(subjectId, actor.userId())) {
            throw new QuestionNotFoundException(questionId);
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

    private static PageQuery pageQuery(int page, int size, String sortBy, String direction) {
        String field = sortBy == null ? "createdAt" : sortBy;
        if (!SORT_FIELDS.contains(field)) {
            throw new IllegalArgumentException("Unsupported question sort field: " + field);
        }
        if (direction != null && !direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
            throw new IllegalArgumentException("Sort direction must be asc or desc");
        }
        return new PageQuery(page, size, field, direction == null || "desc".equalsIgnoreCase(direction));
    }
}
