# Role-Based Access Control

Permission codes are defined centrally in Identity Service and persisted in
its database. Role assignments and token claims are server-derived. The API
Gateway only authenticates/routes traffic; every resource service validates
the JWT and enforces local permission rules.

## Default role-permission matrix

| Role | Default permissions |
| --- | --- |
| `ADMIN` | All defined permissions, including user and role administration. |
| `EXAM_OFFICER` | `SUBJECT_READ`, `QUESTION_READ`, `EXAM_READ`, `EXAM_CREATE`, `EXAM_UPDATE`, `EXAM_START`, `EXAM_CANCEL`, `EXAM_ASSIGN`, and legacy `EXAM_MANAGE`. |
| `LECTURER` | Subject read/create/update/delete and legacy manage; question read/create/update/delete and legacy manage; `LO_READ/CREATE/UPDATE/DELETE`; `SCORE_MANAGE`, `SCORE_GRADE`. |
| `CANDIDATE` | `EXAM_READ`, `SUBMISSION_CREATE/READ/READ_OWN/UPLOAD/SUBMIT`, `SCORE_READ`, `SCORE_READ_OWN`. |

Permissions use resource/action codes such as `USER_CREATE`, `USER_UPDATE`,
`USER_DISABLE`, `SUBJECT_ASSIGN`, and `QUESTION_UPDATE`. Older `*_MANAGE`
codes remain as compatible aliases on existing routes. User-provided role
claims are never accepted; Identity derives token roles and permissions from
database assignments. Only administrators can assign non-candidate roles or
edit role-permission policy.

The database migration seeds this matrix. Role administration cannot grant a
non-administrator role permissions outside its approved defaults. Only an
administrator can manage role-permission assignments or assign elevated roles.

## Service enforcement

| Service | Resource path | Required permission |
| --- | --- | --- |
| Academic | `GET /api/v1/subjects/**` | `SUBJECT_READ` |
| Academic | `POST /api/v1/subjects/**` | `SUBJECT_CREATE` or legacy `SUBJECT_MANAGE` |
| Academic | `PATCH /api/v1/subjects/**` | `SUBJECT_UPDATE` or legacy `SUBJECT_MANAGE` |
| Academic | `DELETE /api/v1/subjects/**` | `SUBJECT_DELETE` or legacy `SUBJECT_MANAGE` |
| Academic | `PUT /api/v1/subjects/{id}/lecturers/{lecturerId}` | `SUBJECT_ASSIGN` |
| Academic | Learning outcome create/read/update/delete | `LO_CREATE`, `LO_READ`, `LO_UPDATE`, `LO_DELETE` |
| Academic | Question read/create/update/delete | `QUESTION_READ`, `QUESTION_CREATE`, `QUESTION_UPDATE`, `QUESTION_DELETE` (or legacy `QUESTION_MANAGE` for writes) |
| Exam | `GET /api/v1/exam-sessions/**` | `EXAM_READ` |
| Exam | `POST /api/v1/exam-sessions/**` | `EXAM_CREATE` or legacy `EXAM_MANAGE` |
| Exam | `PATCH /api/v1/exam-sessions/**` | `EXAM_UPDATE` or legacy `EXAM_MANAGE` |
| Exam | `DELETE /api/v1/exam-sessions/**` | `EXAM_CANCEL` or legacy `EXAM_MANAGE` |
| Exam | `PUT /api/v1/exam-sessions/{id}/officers/{officerId}` | `EXAM_ASSIGN` (administrator only) |
| Exam | `PUT /api/v1/exam-sessions/{id}/candidates/{candidateId}` | `EXAM_ASSIGN` (administrator or assigned officer) |
| Submission | `POST /api/v1/submissions/**` | `SUBMISSION_CREATE` |
| Submission | `GET /api/v1/submissions/**` | `SUBMISSION_READ_OWN` |
| Scoring | `GET /api/v1/scores/**` | `SCORE_READ_OWN` |
| Scoring | other score methods | `SCORE_MANAGE` |

Unrecognized `/api/v1/**` paths are denied by resource services. Each service
validates the JWT independently and applies ownership rules in its application
layer in addition to route permissions. Identity owns account and role
administration. Submission and Scoring business routes remain unimplemented.

## Resource ownership boundary

Academic Service stores lecturer-to-subject assignments locally. Lecturers
can create subjects (which assigns the creator) and administer only assigned
subjects/questions; administrators manage assignments. Unauthorized object
lookups are returned as `404` to avoid disclosing resource existence.

Exam Service stores exam-officer and candidate assignments locally. Officers
can manage only assigned exams and assign candidates within that scope;
administrators can manage all exam sessions and officer assignments.
Candidates can read only assigned exam sessions and cannot modify them.
Legacy sessions are not automatically assigned by the additive migration;
administrators must assign officers/candidates as appropriate. Do not accept
an actor ID or role from request bodies as an authorization source. Identity
never reads another service's database.

Learning outcomes use the same assigned-subject scope as their parent subject.
Their API is implemented by Academic Service and prevents lecturer access
outside assigned subjects. Submission and Scoring business routes remain
unimplemented.
