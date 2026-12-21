ALTER TABLE users
    ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN locked_until TIMESTAMPTZ,
    ADD CONSTRAINT ck_users_failed_login_attempts CHECK (failed_login_attempts >= 0);

ALTER TABLE refresh_tokens
    ADD COLUMN family_id UUID;

UPDATE refresh_tokens
SET family_id = user_id
WHERE family_id IS NULL;

ALTER TABLE refresh_tokens
    ALTER COLUMN family_id SET NOT NULL;

CREATE INDEX ix_refresh_tokens_family_active
    ON refresh_tokens (family_id)
    WHERE revoked_at IS NULL;

INSERT INTO permissions (id, code, description) VALUES
    ('00000000-0000-4000-8000-000000000114', 'USER_CREATE', 'Create user accounts'),
    ('00000000-0000-4000-8000-000000000115', 'USER_UPDATE', 'Update user profiles'),
    ('00000000-0000-4000-8000-000000000116', 'USER_DISABLE', 'Enable or disable user accounts'),
    ('00000000-0000-4000-8000-000000000117', 'SUBJECT_CREATE', 'Create subjects'),
    ('00000000-0000-4000-8000-000000000118', 'SUBJECT_UPDATE', 'Update assigned subjects'),
    ('00000000-0000-4000-8000-000000000119', 'SUBJECT_DELETE', 'Delete assigned subjects'),
    ('00000000-0000-4000-8000-000000000120', 'SUBJECT_ASSIGN', 'Assign lecturers to subjects'),
    ('00000000-0000-4000-8000-000000000121', 'LO_READ', 'Read learning outcomes'),
    ('00000000-0000-4000-8000-000000000122', 'LO_CREATE', 'Create learning outcomes'),
    ('00000000-0000-4000-8000-000000000123', 'LO_UPDATE', 'Update learning outcomes'),
    ('00000000-0000-4000-8000-000000000124', 'LO_DELETE', 'Delete learning outcomes'),
    ('00000000-0000-4000-8000-000000000125', 'QUESTION_CREATE', 'Create questions in assigned subjects'),
    ('00000000-0000-4000-8000-000000000126', 'QUESTION_UPDATE', 'Update questions in assigned subjects'),
    ('00000000-0000-4000-8000-000000000127', 'QUESTION_DELETE', 'Delete questions in assigned subjects'),
    ('00000000-0000-4000-8000-000000000128', 'EXAM_CREATE', 'Create examination sessions'),
    ('00000000-0000-4000-8000-000000000129', 'EXAM_UPDATE', 'Update assigned examination sessions'),
    ('00000000-0000-4000-8000-000000000130', 'EXAM_START', 'Start assigned examination sessions'),
    ('00000000-0000-4000-8000-000000000131', 'EXAM_CANCEL', 'Cancel assigned examination sessions'),
    ('00000000-0000-4000-8000-000000000132', 'EXAM_ASSIGN', 'Assign candidates to examination sessions'),
    ('00000000-0000-4000-8000-000000000133', 'SUBMISSION_READ', 'Read submissions'),
    ('00000000-0000-4000-8000-000000000134', 'SUBMISSION_UPLOAD', 'Upload submission content'),
    ('00000000-0000-4000-8000-000000000135', 'SUBMISSION_SUBMIT', 'Submit examination responses'),
    ('00000000-0000-4000-8000-000000000136', 'SCORE_READ', 'Read scores'),
    ('00000000-0000-4000-8000-000000000137', 'SCORE_GRADE', 'Grade submissions in authorized scope'),
    ('00000000-0000-4000-8000-000000000138', 'SCORE_PUBLISH', 'Publish examination scores')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
CROSS JOIN permissions permission_row
WHERE role_row.code = 'ADMIN'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions existing
      WHERE existing.role_id = role_row.id
        AND existing.permission_id = permission_row.id
  );

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('SUBJECT_READ', 'QUESTION_READ', 'EXAM_READ', 'EXAM_MANAGE',
     'EXAM_CREATE', 'EXAM_UPDATE', 'EXAM_START', 'EXAM_CANCEL', 'EXAM_ASSIGN')
WHERE role_row.code = 'EXAM_OFFICER'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions existing
      WHERE existing.role_id = role_row.id
        AND existing.permission_id = permission_row.id
  );

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('SUBJECT_READ', 'SUBJECT_MANAGE', 'SUBJECT_CREATE', 'SUBJECT_UPDATE', 'SUBJECT_DELETE',
     'QUESTION_READ', 'QUESTION_MANAGE', 'QUESTION_CREATE', 'QUESTION_UPDATE', 'QUESTION_DELETE',
     'LO_READ', 'LO_CREATE', 'LO_UPDATE', 'LO_DELETE', 'SCORE_MANAGE', 'SCORE_GRADE')
WHERE role_row.code = 'LECTURER'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions existing
      WHERE existing.role_id = role_row.id
        AND existing.permission_id = permission_row.id
  );

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('EXAM_READ', 'SUBMISSION_CREATE', 'SUBMISSION_READ_OWN', 'SUBMISSION_READ',
     'SUBMISSION_UPLOAD', 'SUBMISSION_SUBMIT', 'SCORE_READ_OWN', 'SCORE_READ')
WHERE role_row.code = 'CANDIDATE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions existing
      WHERE existing.role_id = role_row.id
        AND existing.permission_id = permission_row.id
  );
