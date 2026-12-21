package com.oralai.academic.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "learning_outcomes")
public class LearningOutcomeJpaEntity {
    @Id
    private UUID id;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, length = 64)
    private String level;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected LearningOutcomeJpaEntity() {}

    LearningOutcomeJpaEntity(
            UUID id, UUID subjectId, String code, String title, String description, String level,
            boolean active, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.subjectId = subjectId;
        this.code = code;
        this.title = title;
        this.description = description;
        this.level = level;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getSubjectId() { return subjectId; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLevel() { return level; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    void update(String code, String title, String description, String level, boolean active, Instant updatedAt) {
        this.code = code;
        this.title = title;
        this.description = description;
        this.level = level;
        this.active = active;
        this.updatedAt = updatedAt;
    }
}
