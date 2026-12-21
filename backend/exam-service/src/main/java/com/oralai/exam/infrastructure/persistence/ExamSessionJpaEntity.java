package com.oralai.exam.infrastructure.persistence;

import com.oralai.exam.domain.ExamStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "exam_sessions")
public class ExamSessionJpaEntity {
    @Id
    private UUID id;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExamStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Version
    @Column(nullable = false)
    private long version;

    protected ExamSessionJpaEntity() {}

    ExamSessionJpaEntity(
            UUID id, UUID subjectId, String title, Instant startTime, Instant endTime,
            int durationMinutes, ExamStatus status, Instant createdAt, Instant updatedAt, UUID createdBy) {
        this.id = id;
        this.subjectId = subjectId;
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.durationMinutes = durationMinutes;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public UUID getSubjectId() { return subjectId; }
    public String getTitle() { return title; }
    public Instant getStartTime() { return startTime; }
    public Instant getEndTime() { return endTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public ExamStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public UUID getCreatedBy() { return createdBy; }
    public long getVersion() { return version; }

    void update(
            UUID subjectId, String title, Instant startTime, Instant endTime,
            int durationMinutes, ExamStatus status, Instant updatedAt) {
        this.subjectId = subjectId;
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.durationMinutes = durationMinutes;
        this.status = status;
        this.updatedAt = updatedAt;
    }
}
