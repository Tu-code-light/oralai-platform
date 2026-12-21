ALTER TABLE exam_sessions
    ADD COLUMN created_by UUID;

CREATE TABLE exam_session_officers (
    exam_session_id UUID NOT NULL REFERENCES exam_sessions (id) ON DELETE CASCADE,
    officer_id UUID NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (exam_session_id, officer_id)
);

CREATE INDEX ix_exam_session_officers_officer
    ON exam_session_officers (officer_id, exam_session_id);

CREATE TABLE exam_session_candidates (
    exam_session_id UUID NOT NULL REFERENCES exam_sessions (id) ON DELETE CASCADE,
    candidate_id UUID NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (exam_session_id, candidate_id)
);

CREATE INDEX ix_exam_session_candidates_candidate
    ON exam_session_candidates (candidate_id, exam_session_id);
