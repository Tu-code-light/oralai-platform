# Architecture Overview

ORALAI is a microservices system. Java services are under `backend/`; the
independently deployable Python AI Core is under `ai-core/`. The `desktop/`,
`web/`, and `infrastructure/` directories are reserved for later work.

The Java backend uses a Gradle multi-project build with independent application
projects and no shared business or persistence module. The build pins Java 25,
Spring Boot 4.2.1, Gradle Wrapper 9.9.4, and Spring Cloud 2026.0.1 for the
gateway. SpringDoc 3.3.0 is the verified Spring Boot 4-compatible release and
is version-catalog managed; it is not added to the initial health-only service
classpath.

Compatibility references:

- [Spring Boot 4.2 system requirements](https://docs.spring.io/spring-boot/4.2/system-requirements.html)
- [Gradle 9.9.4 compatibility matrix](https://docs.gradle.org/9.9.4/userguide/compatibility.html)
- [Spring Cloud 2026.0 release notes](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2026.0-Release-Notes)
- [Spring Cloud Gateway](https://spring.io/projects/spring-cloud-gateway)
- [SpringDoc](https://springdoc.org/)

All six Java applications currently provide only an application entry point and
Actuator health endpoint. This initialization does not introduce business
behavior, databases, or cross-service calls.
