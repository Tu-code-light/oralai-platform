# ORALAI Platform

ORALAI is a microservices platform with Java services, an independently deployable
Python AI Core, and dedicated locations for future desktop, web, and infrastructure
work. The Java services include an authentication/RBAC foundation; business-domain
APIs remain intentionally unimplemented.

## Repository layout

- `backend/` — Gradle multi-project build for the API Gateway and five business services.
- `ai-core/` — FastAPI application skeleton with clean-architecture boundaries.
- `desktop/`, `web/` — reserved for future client applications.
- `infrastructure/` — reserved for deployment and local infrastructure definitions.
- `docs/` — architecture, API, database, security, conventions, and decisions.

## Prerequisites

- JDK 25.
- Gradle Wrapper (included; no local Gradle installation is required).
- Python 3.12 or later for AI Core.
- Docker only when building or running the AI Core container.

## Build the Java backend

From `backend/`, run:

```shell
./gradlew projects
./gradlew build
```

On Windows PowerShell or Command Prompt, use:

```powershell
.\gradlew.bat projects
.\gradlew.bat build
```

Build an individual service from `backend/`:

```shell
./gradlew :identity-service:build
./gradlew :academic-service:build
./gradlew :exam-service:build
./gradlew :submission-service:build
./gradlew :scoring-service:build
./gradlew :api-gateway:build
```

Use the corresponding `.\gradlew.bat :service-name:build` command on Windows.
Each Java service exposes Spring Boot Actuator health at `/actuator/health`.

## Run AI Core tests

From `ai-core/`, create and activate a Python 3.12+ virtual environment, install
the pinned requirements, then run `python -m pytest`.

## Engineering rules

See [docs/AI_RULES.md](docs/AI_RULES.md), the [architecture documentation](docs/architecture/overview.md), and the [security documentation](docs/security/README.md).
