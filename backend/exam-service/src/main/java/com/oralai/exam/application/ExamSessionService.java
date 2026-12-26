package com.oralai.exam.application;

import com.oralai.exam.domain.ExamSession;
import com.oralai.exam.domain.ExamSessionNotFoundException;
import com.oralai.exam.domain.ExamSessionNotDeletableException;
import com.oralai.exam.domain.ExamAccessDeniedException;
import com.oralai.exam.domain.ExamSessionRepository;
import com.oralai.exam.domain.ExamStatus;
import com.oralai.exam.domain.ExamStatusTransitionPolicy;
import com.oralai.exam.domain.InvalidExamStatusTransitionException;
import com.oralai.exam.domain.PageQuery;
import com.oralai.exam.domain.PageResult;
import com.oralai.exam.domain.SubjectCatalog;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExamSessionService {
    private static final Set<String> SORT_FIELDS =
            Set.of("title", "startTime", "endTime", "status", "createdAt", "updatedAt");

    private final ExamSessionRepository sessions;
    private final SubjectCatalog subjects;
    private final Clock clock;

    public ExamSessionService(ExamSessionRepository sessions, SubjectCatalog subjects, Clock clock) {
        this.sessions = sessions;
        this.subjects = subjects;
        this.clock = clock;
    }

    @Transactional
    public ExamSession create(
            UUID subjectId,
            String title,
            Instant startTime,
            Instant endTime,
            int durationMinutes,
            ExamActor actor) {
        requireManager(actor);
        validateTime(startTime, endTime, durationMinutes);
        subjects.requireExists(subjectId);
        Instant now = clock.instant();
        ExamSession created = sessions.save(new ExamSession(
                UUID.randomUUID(), subjectId, title.trim(), startTime, endTime,
                durationMinutes, ExamStatus.DRAFT, now, now, 0, actor.userId()));
        if (actor.isExamOfficer()) {
            sessions.assignOfficer(created.id(), actor.userId(), actor.userId());
        }
        return created;
    }

    @Transactional(readOnly = true)
    public PageResult<ExamSession> list(
            UUID subjectId,
            ExamStatus status,
            int page,
            int size,
            String sortBy,
            String direction,
            ExamActor actor) {
        Set<UUID> allowedExamIds = null;
        if (actor == null || !actor.isAdministrator()) {
            if (actor != null && actor.userId() != null && actor.isExamOfficer()) {
                allowedExamIds = Set.copyOf(sessions.findOfficerExamIds(actor.userId()));
            } else if (actor != null && actor.userId() != null && actor.isCandidate()) {
                allowedExamIds = Set.copyOf(sessions.findCandidateExamIds(actor.userId()));
            } else {
                allowedExamIds = Set.of();
            }
        }
        return sessions.findAll(subjectId, status, allowedExamIds, pageQuery(page, size, sortBy, direction));
    }

    @Transactional(readOnly = true)
    public ExamSession get(UUID id, ExamActor actor) {
        ExamSession session = find(id);
        requireReadScope(session, actor);
        return session;
    }

    @Transactional
    public ExamSession update(
            UUID id, UUID subjectId, String title, Instant startTime, Instant endTime,
            Integer durationMinutes, ExamStatus requestedStatus, ExamActor actor) {
        ExamSession current = find(id);
        requireManageScope(id, actor);
        UUID updatedSubjectId = subjectId == null ? current.subjectId() : subjectId;
        if (subjectId != null && !subjectId.equals(current.subjectId())) {
            subjects.requireExists(subjectId);
        }
        String updatedTitle = title == null ? current.title() : title.trim();
        Instant updatedStart = startTime == null ? current.startTime() : startTime;
        Instant updatedEnd = endTime == null ? current.endTime() : endTime;
        int updatedDuration = durationMinutes == null ? current.durationMinutes() : durationMinutes;
        validateTime(updatedStart, updatedEnd, updatedDuration);

        ExamStatus updatedStatus = current.status();
        if (requestedStatus != null && requestedStatus != current.status()) {
            if (!ExamStatusTransitionPolicy.allows(current.status(), requestedStatus)) {
                throw new InvalidExamStatusTransitionException(current.status(), requestedStatus);
            }
            updatedStatus = requestedStatus;
        }

        return sessions.save(new ExamSession(
                current.id(), updatedSubjectId, updatedTitle, updatedStart, updatedEnd,
                updatedDuration, updatedStatus, current.createdAt(), clock.instant(),
                current.version(), current.createdBy()));
    }

    @Transactional
    public void delete(UUID id, ExamActor actor) {
        requireManageScope(id, actor);
        ExamSession session = find(id);
        if (session.status() != ExamStatus.DRAFT) {
            throw new ExamSessionNotDeletableException(id);
        }
        sessions.delete(session);
    }

    @Transactional
    public void assignOfficer(UUID examSessionId, UUID officerId, ExamActor actor) {
        if (actor == null || !actor.isAdministrator() || actor.userId() == null) {
            throw new ExamAccessDeniedException();
        }
        find(examSessionId);
        sessions.assignOfficer(examSessionId, officerId, actor.userId());
    }

    @Transactional
    public void assignCandidate(UUID examSessionId, UUID candidateId, ExamActor actor) {
        requireManageScope(examSessionId, actor);
        find(examSessionId);
        sessions.assignCandidate(examSessionId, candidateId, actor.userId());
    }

    private ExamSession find(UUID id) {
        return sessions.findById(id).orElseThrow(() -> new ExamSessionNotFoundException(id));
    }

    private void requireManager(ExamActor actor) {
        if (actor == null
                || actor.userId() == null
                || !(actor.isAdministrator() || actor.isExamOfficer())) {
            throw new ExamAccessDeniedException();
        }
    }

    private void requireReadScope(ExamSession session, ExamActor actor) {
        if (actor != null && actor.isAdministrator() && actor.userId() != null) {
            return;
        }
        if (actor != null && actor.userId() != null
                && (actor.isExamOfficer() && sessions.isOfficerAssigned(session.id(), actor.userId())
                        || actor.isCandidate() && sessions.isCandidateAssigned(session.id(), actor.userId()))) {
            return;
        }
        throw new ExamSessionNotFoundException(session.id());
    }

    private void requireManageScope(UUID examSessionId, ExamActor actor) {
        if (actor != null && actor.isAdministrator()) {
            return;
        }
        if (actor == null
                || !actor.isExamOfficer()
                || actor.userId() == null
                || !sessions.isOfficerAssigned(examSessionId, actor.userId())) {
            throw new ExamSessionNotFoundException(examSessionId);
        }
    }

    private static void validateTime(Instant startTime, Instant endTime, int durationMinutes) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be positive");
        }
    }

    private static PageQuery pageQuery(int page, int size, String sortBy, String direction) {
        String field = sortBy == null ? "startTime" : sortBy;
        if (!SORT_FIELDS.contains(field)) {
            throw new IllegalArgumentException("Unsupported exam session sort field: " + field);
        }
        if (direction != null && !direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
            throw new IllegalArgumentException("Sort direction must be asc or desc");
        }
        return new PageQuery(page, size, field, "asc".equalsIgnoreCase(direction) ? false : true);
    }
}
