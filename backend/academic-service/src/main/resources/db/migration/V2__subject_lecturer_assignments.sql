CREATE TABLE subject_lecturers (
    subject_id UUID NOT NULL,
    lecturer_id UUID NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_subject_lecturers PRIMARY KEY (subject_id, lecturer_id),
    CONSTRAINT fk_subject_lecturers_subject FOREIGN KEY (subject_id)
        REFERENCES subjects (id) ON DELETE CASCADE
);

CREATE INDEX ix_subject_lecturers_lecturer_id
    ON subject_lecturers (lecturer_id, subject_id);
