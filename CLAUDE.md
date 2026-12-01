# Tradelume

Trading journal + live chart. Multi-user ready (SaaS later). XAU/USD is the first market; more follow, so keep names and copy market-neutral.
The folder, database and Compose project are still called `gold-tracker` / `gold_tracker`, to keep existing data.

## Stack
- Backend: Spring Boot 4 (latest stable 4.x), Java 21, Maven, PostgreSQL, Flyway, JWT
- Frontend: Next.js (App Router), TypeScript, Tailwind, shadcn/ui, TanStack Query
- Chart: TradingView Lightweight Charts
- Infra: Docker Compose for development; Jenkins, Docker Hub, Argo CD, k3s and Terraform on AWS (`docs/DEVOPS.md`)

## Docs (read the relevant one before working on that area)
- `docs/PRD.md`: scope, features, what is out of scope
- `docs/ARCHITECTURE.md`: modules, real-time flow, auth, calculation rules
- `docs/DATABASE.md`: tables, indexes, V1 schema
- `docs/API.md`: endpoint contract
- `docs/TASKS.md`: current progress, update after each task

## Commands
- DB: `docker compose up -d postgres`
- Backend run: `cd backend && ./mvnw spring-boot:run`
- Backend test: `cd backend && ./mvnw test`
- Frontend dev: `cd frontend && npm run dev`
- Frontend check: `cd frontend && npm run lint && npm run typecheck`

## Rules
- Every user-owned table has `user_id`; every query filters by the authenticated user. Never take `userId` from the request.
- Another user's resource returns 404, not 403.
- Money/price = `BigDecimal` / `NUMERIC(18,5)`, never float/double. Decimals are strings in JSON.
- Timestamps in UTC (`timestamptz` / `Instant`); convert to the user's timezone in the UI only.
  Exception: the server derives `trading_date` from the user's timezone and day cutoff.
- P/L is calculated on the server, never trusted from the client.
- Schema changes only via a new Flyway migration; never edit an applied one.
- DTOs for the API; never expose entities.
- One price-feed connection on the server, broadcast to clients.
- Plan limits go through `PlanLimitService`.
- Never commit secrets. `.env` is local only; document new variables in `.env.example`.
- No new dependency without asking. Check it supports Spring Boot 4 / Jackson 3 first.

## Workflow
- Work on one TASKS.md item at a time. Plan first, then code.
- Contract first: update `docs/API.md` before changing an endpoint.
- Write tests for services (P/L, summary, risk) and for user isolation.
- Run tests/lint before saying a task is done.
- Tick the TASKS.md checkbox when finished.
- Small commits, conventional commit messages. Do not push.
