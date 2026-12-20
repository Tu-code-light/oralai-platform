# API Conventions

Public Java APIs use the `/api/v1` prefix and document endpoints with OpenAPI.
Standardize validation, pagination, timestamps (UTC), UUIDs, success responses,
and errors before adding business endpoints. The API Gateway routes traffic and
does not implement domain behavior.

The current services expose only the Spring Boot Actuator health endpoint.
