# Git Workflow

## Branches

- `main`: production-ready changes.
- `develop`: integration target.
- `feature/<name>`: features and planned work.
- `fix/<name>`: non-urgent bug fixes.
- `hotfix/<name>`: urgent production fixes.

Use pull requests to merge work into protected branches. `main` and `develop`
require one approving review and resolved conversations. Force pushes and branch
deletions are disabled. Keep commits focused and use Conventional Commits.

Never commit secrets. Do not rewrite shared history or force-push shared
branches.
