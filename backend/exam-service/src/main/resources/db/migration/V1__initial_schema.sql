CREATE TABLE exam_sessions (
    id UUID PRIMARY KEY,
    subject_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    duration_minutes INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_exam_sessions_title_not_blank CHECK (length(trim(title)) > 0),
    CONSTRAINT ck_exam_sessions_time_range CHECK (end_time > start_time),
    CONSTRAINT ck_exam_sessions_duration CHECK (duration_minutes > 0),
    CONSTRAINT ck_exam_sessions_status CHECK (
        status IN ('DRAFT', 'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')
    )
);

CREATE INDEX ix_exam_sessions_subject_id ON exam_sessions (subject_id);
CREATE INDEX ix_exam_sessions_status ON exam_sessions (status);
CREATE INDEX ix_exam_sessions_start_time ON exam_sessions (start_time);
