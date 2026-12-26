CREATE TABLE users (
    id UUID PRIMARY KEY,
    full_name VARCHAR(200) NOT NULL,
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_users_full_name_not_blank CHECK (length(trim(full_name)) > 0),
    CONSTRAINT ck_users_email_not_blank CHECK (length(trim(email)) > 0),
    CONSTRAINT ck_users_password_hash_not_blank CHECK (length(password_hash) > 0)
);

CREATE UNIQUE INDEX uq_users_email_ci ON users (lower(email));

CREATE TABLE roles (
    id UUID PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    CONSTRAINT ck_roles_code_not_blank CHECK (length(trim(code)) > 0),
    CONSTRAINT ck_roles_name_not_blank CHECK (length(trim(name)) > 0)
);

CREATE TABLE permissions (
    id UUID PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    CONSTRAINT ck_permissions_code_not_blank CHECK (length(trim(code)) > 0),
    CONSTRAINT ck_permissions_description_not_blank CHECK (length(trim(description)) > 0)
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id)
        REFERENCES roles (id) ON DELETE RESTRICT
);

CREATE INDEX ix_user_roles_role_id ON user_roles (role_id);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL,
    permission_id UUID NOT NULL,
    CONSTRAINT pk_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id)
        REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id)
        REFERENCES permissions (id) ON DELETE CASCADE
);

CREATE INDEX ix_role_permissions_permission_id ON role_permissions (permission_id);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_refresh_tokens_hash_format CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_refresh_tokens_expiry CHECK (expires_at > created_at),
    CONSTRAINT ck_refresh_tokens_revocation CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);

CREATE INDEX ix_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_active_expiry
    ON refresh_tokens (expires_at)
    WHERE revoked_at IS NULL;

INSERT INTO roles (id, code, name) VALUES
    ('00000000-0000-4000-8000-000000000001', 'ADMIN', 'Administrator'),
    ('00000000-0000-4000-8000-000000000002', 'EXAM_OFFICER', 'Exam Officer'),
    ('00000000-0000-4000-8000-000000000003', 'LECTURER', 'Lecturer'),
    ('00000000-0000-4000-8000-000000000004', 'CANDIDATE', 'Candidate');

INSERT INTO permissions (id, code, description) VALUES
    ('00000000-0000-4000-8000-000000000101', 'USER_READ', 'Read user accounts'),
    ('00000000-0000-4000-8000-000000000102', 'USER_MANAGE', 'Create and manage user accounts'),
    ('00000000-0000-4000-8000-000000000103', 'ROLE_MANAGE', 'Assign roles and manage role permissions'),
    ('00000000-0000-4000-8000-000000000104', 'SUBJECT_READ', 'Read subjects'),
    ('00000000-0000-4000-8000-000000000105', 'SUBJECT_MANAGE', 'Manage assigned subjects'),
    ('00000000-0000-4000-8000-000000000106', 'QUESTION_READ', 'Read questions'),
    ('00000000-0000-4000-8000-000000000107', 'QUESTION_MANAGE', 'Manage authorized questions'),
    ('00000000-0000-4000-8000-000000000108', 'EXAM_READ', 'Read examination sessions'),
    ('00000000-0000-4000-8000-000000000109', 'EXAM_MANAGE', 'Manage examination sessions'),
    ('00000000-0000-4000-8000-000000000110', 'SUBMISSION_CREATE', 'Create examination submissions'),
    ('00000000-0000-4000-8000-000000000111', 'SUBMISSION_READ_OWN', 'Read own submissions'),
    ('00000000-0000-4000-8000-000000000112', 'SCORE_READ_OWN', 'Read own scores'),
    ('00000000-0000-4000-8000-000000000113', 'SCORE_MANAGE', 'Manage authorized scores');

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
CROSS JOIN permissions permission_row
WHERE role_row.code = 'ADMIN';

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('SUBJECT_READ', 'QUESTION_READ', 'EXAM_READ', 'EXAM_MANAGE')
WHERE role_row.code = 'EXAM_OFFICER';

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('SUBJECT_READ', 'SUBJECT_MANAGE', 'QUESTION_READ', 'QUESTION_MANAGE', 'SCORE_MANAGE')
WHERE role_row.code = 'LECTURER';

INSERT INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row ON permission_row.code IN
    ('EXAM_READ', 'SUBMISSION_CREATE', 'SUBMISSION_READ_OWN', 'SCORE_READ_OWN')
WHERE role_row.code = 'CANDIDATE';
