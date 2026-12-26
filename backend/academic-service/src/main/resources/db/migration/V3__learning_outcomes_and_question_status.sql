ALTER TABLE questions
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ADD CONSTRAINT ck_questions_status CHECK (status IN ('ACTIVE', 'INACTIVE'));

CREATE INDEX ix_questions_status ON questions (status);

CREATE TABLE learning_outcomes (
    id UUID PRIMARY KEY,
    subject_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    level VARCHAR(64) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_learning_outcomes_subject FOREIGN KEY (subject_id)
        REFERENCES subjects (id) ON DELETE RESTRICT,
    CONSTRAINT ck_learning_outcomes_code_not_blank CHECK (length(trim(code)) > 0),
    CONSTRAINT ck_learning_outcomes_title_not_blank CHECK (length(trim(title)) > 0),
    CONSTRAINT ck_learning_outcomes_level_not_blank CHECK (length(trim(level)) > 0)
);

CREATE UNIQUE INDEX uq_learning_outcomes_subject_code_ci
    ON learning_outcomes (subject_id, lower(code));

CREATE INDEX ix_learning_outcomes_subject_id
    ON learning_outcomes (subject_id);

CREATE TABLE question_learning_outcomes (
    question_id UUID NOT NULL,
    learning_outcome_id UUID NOT NULL,
    CONSTRAINT pk_question_learning_outcomes PRIMARY KEY (question_id, learning_outcome_id),
    CONSTRAINT fk_question_learning_outcomes_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_question_learning_outcomes_outcome FOREIGN KEY (learning_outcome_id)
        REFERENCES learning_outcomes (id) ON DELETE RESTRICT
);

CREATE INDEX ix_question_learning_outcomes_outcome
    ON question_learning_outcomes (learning_outcome_id, question_id);
