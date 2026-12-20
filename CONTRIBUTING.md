# Contributing

## Branches

- `main` is production-ready.
- `develop` is the integration branch.
- Use `feature/<short-description>`, `fix/<short-description>`, or
  `hotfix/<short-description>` for work.

Open pull requests into `develop` for normal work and into `main` for releases or
urgent fixes. Protected branches require at least one approval and resolved
conversations. Do not force-push shared branches, rewrite history, or commit
credentials.

## Changes

1. Read [docs/AI_RULES.md](docs/AI_RULES.md) and the relevant architecture docs.
2. Keep changes within the authorized service and respect service ownership.
3. Add or update tests, and run the affected service's build/test commands.
4. Validate database migrations and API contracts when those are changed.
5. Update documentation that is directly affected.
6. Use Conventional Commits, for example `feat(identity): add login endpoint`.

## Java build

Run the Gradle Wrapper from `backend/`:

```shell
./gradlew :identity-service:build
```

On Windows, run `.\gradlew.bat :identity-service:build`.
