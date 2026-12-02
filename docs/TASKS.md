# Tasks

One item per session. Tick it when tests pass.

## Week 1: Setup and auth
- [x] 1.1 `git init`, first commit, create `.env`, start Postgres
- [x] 1.2 Generate the backend (Boot latest stable 4.x, Java 21, Maven, `com.tradelume`) into `backend/`, keeping `backend/CLAUDE.md`. Load the root `.env` with `spring.config.import=optional:file:../.env[.properties]`
- [x] 1.3 Generate the frontend. `create-next-app` refuses a non-empty folder, so generate it in a temp folder and copy it into `frontend/`, keeping `frontend/CLAUDE.md`. Add shadcn/ui and a `typecheck` script (`tsc --noEmit`)
- [x] 1.4 Flyway `V1__init.sql` from DATABASE.md + Testcontainers base test
- [x] 1.5 Error handling, Clock bean, JSON decimals as strings, API versioning, Swagger (confirm springdoc supports this Boot version)
- [x] 1.6 Backend auth: register, login, refresh rotation, logout, rate limit + tests
- [x] 1.7 Frontend: API client, login/register, protected layout, `/api` rewrite
- [x] 1.8 GitHub Actions: backend tests, frontend lint + typecheck + build

## Week 2: Trades
- [x] 2.1 User settings and accounts (API + UI): personal/demo, dollar/cent, account switcher
- [x] 2.2 P/L calculator + unit tests (buy, sell, fees, credits, rounding)
- [x] 2.3 Trading-date calculator + unit tests (cutoff, DST, timezones)
- [x] 2.4 Trade CRUD API + user isolation tests
- [x] 2.5 `PlanLimitService` with configurable limits
- [x] 2.6 Trade list, filters and form UI
- [x] 2.7 Screenshot upload

## Week 3: Live chart
- [x] 3.1 Choose the price provider (PRD open decisions)
- [x] 3.2 `PriceProvider` interface + fake provider
- [x] 3.3 Feed service: reconnect, throttle, stale detection
- [x] 3.4 STOMP broadcast with JWT on CONNECT
- [x] 3.5 Candle history endpoint + live candle builder
- [x] 3.6 Chart UI with timeframes, bid/ask and stale state
- [x] 3.7 Real provider client

## Week 4: Daily P/L and dashboard
- [x] 4.1 Daily summary recompute in the trade transaction + concurrency test
- [x] 4.2 Rebuild when timezone or cutoff changes
- [x] 4.3 Summary API + calendar UI
- [x] 4.4 Analytics overview and equity curve API + tests
- [x] 4.5 Dashboard UI

## Week 5: Risk, journal, analytics
- [x] 5.1 Lot size calculator (API + UI)
- [x] 5.2 Daily loss limit, max trades per day, warning banner
- [x] 5.3 Tags, emotion and rating
- [x] 5.4 Breakdown analytics (session, weekday, hour, setup)

## Deployment (DEVOPS.md)
- [x] D1 Backend (temurin 21 JRE, layered jar) and frontend Dockerfiles, `docker-compose.smoke.yml`
- [x] D1 Health checks, structured logs
- [x] k3s, Argo CD and Cloudflare Tunnel on a server made by hand
- [ ] D2 Terraform: take over the server, network and firewall; state bucket, budget alerts
- [x] D3 The GitOps repository, connected to Argo CD
- [x] D4 Registration can be closed; the client address is read behind Cloudflare
- [ ] D4 First deployment: Sealed Secrets, `CLIENT_IP_HEADER=CF-Connecting-IP`, registration opened only for the owner
- [ ] D5 Jenkins server and pipeline: test, build, scan, smoke test, push
- [ ] D6 Jenkins updates the GitOps repository
- [ ] D7 Nightly backups of the database and uploads to S3 (gitops `backup.yaml`), restore check (`jobs/restore-check.yaml`). Tick after the first backup is restored on the server
- [ ] D7 Rollback drill, destroy and rebuild

## Chart
- [x] Indicators, drawing tools, expanded chart
- [x] ICT patterns: sessions, levels and sweeps, fair value gaps, structure shifts, setups. Not tested for profit

## Later
- [ ] Demo trading: settle first whether the price provider allows saving fill prices (PRICE_PROVIDERS.md)
- [ ] Demo trading: Open and close demo trades at the live bid/ask (server-side fill, stale and closed-market checks, idempotent requests) + tests
- [ ] Demo trading: Stop loss and take profit triggered by ticks, safe across restarts + concurrency tests
- [ ] Demo trading: Buy/sell panel on the chart, open positions with live floating P/L
- [ ] Demo trading: Balance checks and demo reset
- [ ] Goals, alerts, CSV import, report export, chart markers
- [ ] Email verification, password reset, Google login
- [ ] Redis, multiple backend instances
- [ ] Stripe plans, admin panel, public profile (check the price data license first)
