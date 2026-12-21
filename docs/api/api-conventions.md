# API Conventions

## Base URL and versioning

- Local clients should use the API Gateway: `http://localhost:8080`.
- Service-local URLs are listed in [README.md](./README.md).
- Business endpoints use `/api/v1`; breaking changes require a new version.
- UUIDs use the canonical hyphenated representation.
- Date/time inputs and outputs use ISO-8601 UTC instants (for example
  `2030-01-02T10:00:00Z`).

## Authentication

Send a user access token with protected requests:

```http
Authorization: Bearer <access-token>
```

Identity login, refresh, and logout endpoints accept their existing
unauthenticated request contracts. The service-token endpoint uses HTTP Basic
credentials and is intended only for trusted service callers. Never send
service credentials from Desktop or Web clients.

## Success and error bodies

Academic and Exam business APIs return:

```json
{
  "success": true,
  "message": "Operation completed successfully",
  "data": {},
  "timestamp": "2030-01-02T10:00:00Z"
}
```

Errors use:

```json
{
  "success": false,
  "message": "Validation failed",
  "code": "VALIDATION_ERROR",
  "errors": [],
  "timestamp": "2030-01-02T10:00:00Z"
}
```

Validation details, when available, are objects with `field` and `message`.
Identity endpoints keep their existing direct response and RFC-style error
contracts to avoid breaking OP-4 clients. Gateway authentication, rate-limit,
and upstream-connectivity errors use the standard error shape.

## Pagination, sorting, and filtering

Collection endpoints accept `page` (zero-based, default `0`) and `size`
(default `20`, maximum `100`). Paginated `data` contains `items`, `page`,
`size`, `totalElements`, `totalPages`, `first`, and `last`.

`sortBy` is case-sensitive and restricted to each endpoint's documented
allowlist. `direction` accepts `asc` or `desc`; unsupported fields/directions
return `400`. Defaults:

- Subjects: `sortBy=code`, `direction=asc`.
- Questions: `sortBy=createdAt`, `direction=desc`.
- Exam sessions: `sortBy=startTime`, `direction=asc`.

Question filters are `subjectId`, `learningOutcomeId`, `difficulty`
(`EASY`, `MEDIUM`, `HARD`), `questionType` (`OPEN_ENDED`, `SHORT_ANSWER`,
`ESSAY`), `status` (`ACTIVE`, `INACTIVE`), and `keyword`. Question results
include their linked `learningOutcomeIds`; creating or updating those links
requires every outcome to belong to the question's subject. Question status
defaults to `ACTIVE`.
Learning outcomes are listed at
`GET /api/v1/subjects/{subjectId}/learning-outcomes` and support `page`,
`size`, and `sortBy` (`code`, `title`, `level`, `createdAt`, `updatedAt`).
The level field is a bounded string because no project-approved taxonomy
exists yet; clients should treat it as an opaque value.
Exam sessions support `subjectId` and `status` filters.

## HTTP status codes

| Status | Meaning |
| --- | --- |
| `200` | Read, update, or delete completed |
| `201` | Resource created |
| `400` | Invalid request, validation error, or unknown subject reference |
| `401` | Missing or invalid authentication |
| `403` | Authenticated caller lacks the required permission |
| `404` | Resource not found |
| `409` | Unique/dependency conflict, concurrent update, or invalid status transition |
| `429` | Authentication endpoint rate limit exceeded |
| `503` | Required upstream service unavailable |
| `504` | Upstream request timed out |

## Permissions

Academic fine-grained actions use `SUBJECT_READ/CREATE/UPDATE/DELETE/ASSIGN`,
`LO_READ/CREATE/UPDATE/DELETE`, `QUESTION_READ/CREATE/UPDATE/DELETE`, and
`EXAM_READ/CREATE/UPDATE/CANCEL/ASSIGN`. Existing `*_MANAGE` grants remain
compatible on their original write routes. Resource ownership is also checked
inside Academic and Exam Service; see [RBAC and ownership](../security/rbac.md).
The Gateway authenticates and routes; each service independently validates
tokens and enforces permissions.

## CORS and correlation

The Gateway allows configured web origins via `CORS_ALLOWED_ORIGINS` (default
development origins are `http://localhost:3000` and `http://localhost:5173`).
Allowed request headers include `Authorization`, `Content-Type`, and
`X-Correlation-ID`; allowed methods are `GET`, `POST`, `PUT`, `PATCH`, `DELETE`,
and `OPTIONS`. Credentialed requests are enabled only for the configured
origins; production must set explicit trusted origins and must not use `*`.
The Gateway validates or generates `X-Correlation-ID`,
returns it to the caller, and forwards it to the selected service.
The Gateway applies a process-local token-bucket limit of 10 requests/minute
per source address to login, and 30 requests/minute to refresh and service-token
requests. A `429` response includes `Retry-After`. Cluster-wide limits require
a shared rate-limit backend and are not implied by this local configuration.

## Migration and compatibility notes

Do not expose persistence entities. Cross-service identifiers remain UUID
references and are never database foreign keys. Identity's OP-4 API response
shape is a documented compatibility exception until a separately versioned
contract change is approved.
