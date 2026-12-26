package com.oralai.academic.infrastructure.persistence;

import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.QuestionType;
import com.oralai.academic.domain.QuestionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.JoinTable;
import jakarta.persistence.JoinColumn;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class QuestionJpaEntity {
    @Id
    private UUID id;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(nullable = false, length = 10000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 32)
    private QuestionType questionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Difficulty difficulty;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal points;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private QuestionStatus status;

    @ManyToMany
    @JoinTable(
            name = "question_learning_outcomes",
            joinColumns = @JoinColumn(name = "question_id"),
            inverseJoinColumns = @JoinColumn(name = "learning_outcome_id"))
    private Set<LearningOutcomeJpaEntity> learningOutcomes = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected QuestionJpaEntity() {}

    QuestionJpaEntity(
            UUID id, UUID subjectId, String content, QuestionType questionType,
            Difficulty difficulty, BigDecimal points, Instant createdAt, Instant updatedAt,
            QuestionStatus status) {
        this.id = id;
        this.subjectId = subjectId;
        this.content = content;
        this.questionType = questionType;
        this.difficulty = difficulty;
        this.points = points;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getSubjectId() { return subjectId; }
    public String getContent() { return content; }
    public QuestionType getQuestionType() { return questionType; }
    public Difficulty getDifficulty() { return difficulty; }
    public BigDecimal getPoints() { return points; }
    public QuestionStatus getStatus() { return status; }
    public Set<LearningOutcomeJpaEntity> getLearningOutcomes() { return learningOutcomes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    void update(
            UUID subjectId, String content, QuestionType questionType,
            Difficulty difficulty, BigDecimal points, QuestionStatus status,
            Set<LearningOutcomeJpaEntity> learningOutcomes, Instant updatedAt) {
        this.subjectId = subjectId;
        this.content = content;
        this.questionType = questionType;
        this.difficulty = difficulty;
        this.points = points;
        this.status = status;
        this.learningOutcomes = new HashSet<>(learningOutcomes);
        this.updatedAt = updatedAt;
    }
}
