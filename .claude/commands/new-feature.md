---
description: Plan and implement one TASKS.md item (backend + frontend + tests)
argument-hint: [task name or number]
---
Implement this task: $ARGUMENTS

If no task is given, use the first unchecked item in `docs/TASKS.md`.

1. Read `docs/TASKS.md` and the docs related to the task.
2. Propose a short plan: files, migration, endpoints, tests. List open questions. Wait for approval.
3. If the API changes, update `docs/API.md` first.
4. If the schema changes, add a new Flyway migration and update `docs/DATABASE.md`.
5. Implement only the parts this task needs. Follow the CLAUDE.md rules.
6. Add tests: happy path, validation, and another user's data returning 404.
7. Run the backend tests and/or frontend lint + typecheck. Fix failures.
8. Tick the item in `docs/TASKS.md` and summarize what changed, including anything not done.
