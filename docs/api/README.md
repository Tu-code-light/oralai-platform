# ORALAI API Documentation

The public API uses `/api/v1` and is exposed through the API Gateway at
`http://localhost:8080`. The gateway routes requests without implementing
business logic; each protected service independently validates the caller's
JWT and permissions.

## Service endpoints

| Service | Local base URL | Swagger UI | OpenAPI JSON |
| --- | --- | --- | --- |
| Identity | `http://localhost:8081` | `http://localhost:8081/swagger-ui/index.html` | `identity-service.json` |
| Academic | `http://localhost:8082` | `http://localhost:8082/swagger-ui/index.html` | `academic-service.json` |
| Exam | `http://localhost:8083` | `http://localhost:8083/swagger-ui/index.html` | `exam-service.json` |
| Submission | `http://localhost:8084` | `http://localhost:8084/swagger-ui/index.html` | `submission-service.json` |
| Scoring | `http://localhost:8085` | `http://localhost:8085/swagger-ui/index.html` | `scoring-service.json` |

OpenAPI files are generated from each running service's SpringDoc
`/v3/api-docs` endpoint and exported under this directory. Submission and
Scoring currently publish foundation specifications only; no business API
operations are implemented for those services.

## Implemented business endpoints

### Academic Service

- `POST`, `GET` collection, `GET` by ID, `PATCH`, and `DELETE`
  `/api/v1/subjects`
- `POST`, `GET` collection, `GET` by ID, `PATCH`, and `DELETE`
  `/api/v1/questions`
- `POST`, `GET` collection under a subject, `GET` by ID, `PATCH`, and `DELETE`
  for `/api/v1/subjects/{subjectId}/learning-outcomes` and
  `/api/v1/learning-outcomes/{id}`
- Subject deletion returns `409` while questions or learning outcomes
  reference it; learning outcome deletion returns `409` while questions refer
  to it.
- Questions support subject, learning outcome, difficulty, question type,
  status, and keyword filters, pagination, and allowlisted sorting. Questions
  may be linked to multiple learning outcomes of the same subject.
- Learning outcome `level` is an opaque string until the project approves a
  shared taxonomy.

### Exam Service

- `POST`, `GET` collection, `GET` by ID, `PATCH`, and `DELETE`
  `/api/v1/exam-sessions`
- Subject IDs are checked through Academic Service's authenticated HTTP API.
- New sessions start as `DRAFT`; deletion is limited to `DRAFT`.
- Status transitions are explicit; see the Exam OpenAPI document.

### Identity Service

Authentication and user-management endpoints remain as implemented by OP-4.
Their existing response bodies are intentionally unchanged for compatibility.

See [api-conventions.md](./api-conventions.md) for request, response,
pagination, filtering, sorting, CORS, and error conventions.
