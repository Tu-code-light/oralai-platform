CREATE TABLE subjects (
    id UUID PRIMARY KEY,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_subjects_code_not_blank CHECK (length(trim(code)) > 0),
    CONSTRAINT ck_subjects_name_not_blank CHECK (length(trim(name)) > 0)
);

CREATE UNIQUE INDEX uq_subjects_code_ci ON subjects (lower(code));

CREATE TABLE questions (
    id UUID PRIMARY KEY,
    subject_id UUID NOT NULL,
    content VARCHAR(10000) NOT NULL,
    question_type VARCHAR(32) NOT NULL,
    difficulty VARCHAR(16) NOT NULL,
    points NUMERIC(10, 2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_questions_subject FOREIGN KEY (subject_id)
        REFERENCES subjects (id) ON DELETE RESTRICT,
    CONSTRAINT ck_questions_content_not_blank CHECK (length(trim(content)) > 0),
    CONSTRAINT ck_questions_points_positive CHECK (points > 0),
    CONSTRAINT ck_questions_type CHECK (question_type IN ('OPEN_ENDED', 'SHORT_ANSWER', 'ESSAY')),
    CONSTRAINT ck_questions_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD'))
);

CREATE INDEX ix_questions_subject_id ON questions (subject_id);
CREATE INDEX ix_questions_difficulty ON questions (difficulty);
CREATE INDEX ix_questions_question_type ON questions (question_type);
CREATE INDEX ix_questions_created_at ON questions (created_at DESC);
