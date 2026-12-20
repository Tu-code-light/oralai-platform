# Java Coding Standard

- Use Java 25 with UTF-8 source encoding and the Gradle Wrapper.
- Use the package roots `com.oralai.gateway`, `com.oralai.identity`,
  `com.oralai.academic`, `com.oralai.exam`, `com.oralai.submission`, and
  `com.oralai.scoring`.
- Business services follow `domain/`, `application/`, `infrastructure/`, and
  `presentation/` boundaries. Keep domain code independent of Spring and JPA.
- Use constructor injection, thin controllers, explicit transactions, and
  immutable records for suitable DTOs.
- Never expose persistence entities over REST. Prefer composition, avoid
  unnecessary interfaces and God Classes, and use `BigDecimal` for precise
  decimal calculations.
- Keep source formatting conventional; classes use PascalCase, methods and
  variables camelCase, constants UPPER_SNAKE_CASE, and packages lowercase.
