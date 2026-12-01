# Architecture

## Overview
```
Price provider (WebSocket or polling)
        │  one connection only
        ▼
Spring Boot: PriceFeedService → latest tick + candle builder
        │  STOMP /topic/xauusd
        ▼
Next.js clients (many users)

Next.js ←── REST /api/v1 ──→ Spring Boot ←── JPA ──→ PostgreSQL
```
In production Traefik (DEVOPS.md) serves everything from one origin: `/` → Next.js, `/api` and `/ws` → Spring Boot.
In development Next.js rewrites `/api` to the backend, so the auth cookie stays same-origin; the WebSocket connects directly.

## Backend modules (`com.tradelume`)
| Module | Responsibility |
|---|---|
| auth | Register, login, refresh, JWT |
| user | Profile and settings (timezone, day cutoff, risk limits) |
| account | Trading accounts |
| trade | CRUD, P/L calculation, tags |
| summary | Daily/monthly summaries, calendar |
| analytics | Win rate, profit factor, drawdown, breakdowns |
| risk | Lot calculator, limit status |
| price | Provider client, candles, broadcaster |
| alert | Price alerts (later) |
| billing | Plans and limits (Stripe later) |
| common | Errors, audit, config |

Controller → Service → Repository. Modules call each other's services, not repositories.

## Frontend structure
```
app/(auth)/login, register
app/(app)/dashboard, trades, calendar, analytics, settings
components/<feature>/   chart, trades, dashboard, calendar, risk, ui
lib/                    api.ts, auth, price socket, formatting
```

## Auth
- Access token: JWT, 15 min, kept in browser memory, sent as `Authorization: Bearer`.
- Refresh token: random value in an HttpOnly, SameSite=Strict cookie (Secure in production), path `/api/v1/auth`. Only its hash is stored. Rotated on use; reuse of a revoked token revokes the whole family.
- Passwords: BCrypt through Spring's `DelegatingPasswordEncoder`. Maximum 72 bytes.
- Rate limits on login, register and refresh.
- STOMP `CONNECT` must carry a valid access token; clients cannot send anything, and a connection ends with its token. Slow clients are disconnected instead of buffering without limit.

## Real-time price
- `PriceProvider` interface with a `fake` implementation (random walk) for development and tests.
- Ticks are throttled to about 2-4 broadcasts per second. Reconnect uses exponential backoff.
- Stale: no tick for 15 s while the market is open. Gold closes on weekends and has a daily break, so silence is not always a fault. Hours: Sunday 18:00 to Friday 17:00 New York time, with a break from 17:00 to 18:00. Holidays are not known, so a holiday shows as stale. A fresh price always counts as live, also outside these hours.
- The age of a price is taken from its own time, so an old quote sent on connecting is not live.
- A connection that is open but silent for 30 s during market hours is replaced. The wait before reconnecting only starts again at 1 s after a price has arrived.
- Candles use bid price, bucket start in UTC (a day starts at 00:00 UTC). History comes from the provider and is cached in memory; the live candle is built from every tick. After a reconnect the history is loaded again on the next request, so missed minutes are filled in. A failed load is not tried again for 10 s, and the cached candles are served meanwhile.
- Multiple backend instances: only one may hold the feed (a separate worker or leader lock), sharing ticks by Redis pub/sub.

## Calculation rules
All arithmetic uses BigDecimal. Store 5 decimals, show 2, round HALF_UP. XAU/USD contract size: 1 lot = 100 oz.

**P/L** (closed trades only)
```
buy:  gross = (exit - entry) × lot × 100
sell: gross = (entry - exit) × lot × 100
net pnl = gross - fees
```
`fees` is positive for a cost and negative for a credit (e.g. positive swap). Example: buy 0.10 at 2650.00, exit 2655.50, fees 0.70 → 55.00 - 0.70 = **54.30**.

**Cent accounts (USC):** 1 cent lot is 1/100 of a normal lot, and amounts are in cents. The two factors of 100 cancel out, so every formula here is used unchanged and gives cents: the example above is 54.30 cents. Divide by 100 only to show dollars. Never add amounts of different currencies.

**Demo margin** (later, with demo trading): `margin = price × lot × 100 / leverage`, in the account's currency.

**Trading date** (from `closed_at`)
```
local = closed_at in the user's timezone
cutoff 00:00          → local date
local time <  cutoff  → local date
local time >= cutoff  → local date + 1 day
```
Changing timezone or cutoff recomputes all trading dates and summaries for that user, in the transaction that saves the setting: the user module publishes `TradingDayChanged`, and the trade module handles it synchronously.

**Daily summary:** on every trade change, lock the account row, then recompute the affected dates (old and new) from trades, in the same transaction. Recomputing avoids drift; the lock avoids concurrent overwrites. Locks are always taken in the order user, account, trade. `trade_count` counts closed trades; a day without any has no row.

**Analytics**
- win: net pnl > 0, loss: net pnl < 0, otherwise break-even
- win rate = wins / (wins + losses); null if there are none
- profit factor = total wins / |total losses|; null if there are no losses
- equity = start balance + running net pnl ordered by `closed_at`
- max drawdown = largest fall from an equity peak, in money and % of that peak
- breakdowns group closed trades by when they were opened; a trade with several tags counts in each
- sessions by `opened_at` in fixed UTC ranges: Asia 00-07, London 07-13, New York 13-21, Off 21-24
- weekday and hour use the user's timezone

**Lot size**
```
lot = (balance × riskPercent / 100) / (|entry - stopLoss| × 100)
```
Round down to 0.01. Below 0.01, return 0 with a warning. Example: 10,000 at 1% with a 5.00 stop → **0.20 lot**.

**Limits:** daily loss is today's net closed P/L against the limit. Trade count uses trades opened today, with the same cutoff rule. Both cover all personal accounts together, also archived ones; amounts in cents are divided by 100, because the loss limit is in dollars.

## Scale rules
- Stateless backend (JWT); Redis for shared cache and ticks later
- Plan limits only in `PlanLimitService`
- Bucket4j rate limiting on auth and write endpoints (shared store when running several instances)
- Flyway for all schema changes
- Soft delete on trades; audit fields on tables
- Screenshots: private local volume first, S3-compatible storage later. PNG and JPEG only, 5 MB and 20 megapixels; re-encoded to drop hidden data; the server generates the file name; ownership is checked on download
