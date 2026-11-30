# API contract

Base path `/api/v1`. JSON. All endpoints need `Authorization: Bearer <token>` unless marked public.

## Conventions
- Decimals are strings (`"2650.50"`); timestamps are ISO-8601 UTC; ids are UUIDs
- Lists: `?page=0&size=20` → `{ "items": [], "page": 0, "size": 20, "total": 0 }`
- `accountId` is optional on summary, analytics and risk status; the default is all active accounts
- `from` and `to` are trading dates, both inclusive
- Errors are `application/problem+json`:
```json
{ "type": "about:blank", "title": "Validation failed", "status": 400,
  "code": "VALIDATION_ERROR", "errors": [{ "field": "lot", "message": "must be greater than 0" }] }
```
| Status | `code` | Meaning |
|---|---|---|
| 400 | `VALIDATION_ERROR` | A field or parameter is invalid; `errors` lists each one |
| 400, 405, 406, 413, 415 | `MALFORMED_REQUEST` | Unreadable body, or wrong method, media type or size |
| 401 | `UNAUTHORIZED` | Missing or expired token |
| 403 | `PLAN_LIMIT_REACHED` | Plan limit reached |
| 404 | `NOT_FOUND` | Not found, or belongs to another user; also an unknown API version |
| 409 | `CONFLICT` | Duplicate, or stale `version` |
| 429 | `RATE_LIMITED` | Rate limited |
| 500 | `INTERNAL_ERROR` | Unexpected error; details are only in the server log |

`errors` is present only with `VALIDATION_ERROR`. `detail` and `instance` may also be present; clients should rely on `code`.
In development, Swagger UI is at `/swagger-ui.html` on the backend. It is off in production.

## Auth (public)
| Method | Path | Body | Result |
|---|---|---|---|
| POST | /auth/register | email, password, displayName | 201 access token + cookie |
| POST | /auth/login | email, password | 200 access token + cookie |
| POST | /auth/refresh | refresh cookie | 200 access token + new cookie |
| POST | /auth/logout | refresh cookie | 204, cookie cleared |

- `email` is case-insensitive, up to 254 characters. `password` is at least 8 characters and at most 72 bytes in UTF-8. `displayName` is 1-100 characters
- Register returns 409 for an email that is already registered. Login returns the same 401 for an unknown email and a wrong password
- The cookie is `refresh_token`: HttpOnly, SameSite=Strict, Secure in production, path `/api/v1/auth`. Each token works once; using an old one returns 401 and revokes the whole family
- Logout always returns 204, also without a valid cookie
- Limits per client IP (IPv6: per /64): login 10 per minute, register 5 per hour, refresh 30 per minute. 429 has a `Retry-After` header in seconds
- The `Authorization` header is ignored on these endpoints

```json
{ "accessToken": "eyJ...", "expiresIn": 900, "user": { "id": "...", "email": "a@example.com", "displayName": "A" } }
```

## User, accounts, tags
| Method | Path | Notes |
|---|---|---|
| GET / PUT | /me | profile and settings; PUT replaces all of them |
| GET / POST | /accounts | GET lists active accounts, oldest first, as a plain array; POST 201 |
| PUT / DELETE | /accounts/{id} | PUT replaces all fields; DELETE archives (204). An archived account is 404 |
| GET / POST | /tags | type SETUP or MISTAKE |
| PUT / DELETE | /tags/{id} | |

`/me` (PUT takes the same fields without `id`, `email` and `plan`):
```json
{ "id": "...", "email": "a@example.com", "displayName": "A", "plan": "FREE", "timezone": "Asia/Phnom_Penh",
  "dayCutoff": "17:00", "dailyLossLimit": "250.00", "maxTradesPerDay": 5 }
```
- `displayName` 1-100 characters; `timezone` is an IANA region such as `Asia/Phnom_Penh`, not an offset; `dayCutoff` is `HH:mm`
- `dailyLossLimit` is null for no limit, otherwise greater than 0; `maxTradesPerDay` is null or 1-1000

Account:
```json
{ "id": "...", "type": "DEMO", "currency": "USC", "name": "Practice", "broker": null,
  "startBalance": "5000.00", "leverage": 500, "createdAt": "2026-11-30T08:00:00Z" }
```
- POST takes `type`, `currency`, `name`, `broker`, `startBalance`, `leverage`. PUT takes `name`, `broker`, `startBalance`
- `type` (PERSONAL or DEMO), `currency` (USD, or USC for US cents) and `leverage` cannot be changed later
- `name` is 1-100 characters; `broker` is optional, up to 100 characters
- PERSONAL: `startBalance` is 0 or more, and can be changed later, which moves the equity curve. No `leverage`
- DEMO: `startBalance` is 10-1000 in USD or 1000-10000 in USC; `leverage` is a whole number from 100 to 2000. No `broker`. PUT changes only `name` (send `startBalance` as null)
- One active DEMO account per currency; a second one is 409. Archive it to start again
- Money that users enter here has at most 13 digits before the point and 2 after

## Trades
| Method | Path | Notes |
|---|---|---|
| GET | /trades | filters: accountId, status (OPEN/CLOSED), side, tagId, from, to |
| POST | /trades | 201 |
| GET / PUT / DELETE | /trades/{id} | PUT needs `version`; DELETE is soft (204) |
| POST / GET / DELETE | /trades/{id}/screenshot | multipart upload on POST, PNG/JPEG/WebP, 5 MB |

Open trades have no trading date, so `from`/`to` filter them by `openedAt` with the same cutoff rule.

Create request (omit `exitPrice` and `closedAt` for an open trade; send both to close it):
```json
{ "accountId": "...", "side": "BUY", "lot": "0.10", "entryPrice": "2650.00", "exitPrice": "2655.50",
  "stopLoss": "2645.00", "takeProfit": "2660.00", "fees": "0.70",
  "openedAt": "2026-11-30T08:00:00Z", "closedAt": "2026-11-30T09:15:00Z",
  "notes": "London breakout", "emotion": "calm", "rating": 4, "tagIds": [] }
```
The response adds `id`, `symbol`, `status`, `pnl` (`"54.30"`), `tradingDate`, `version`. A `pnl` sent by the client is ignored.

## Summary
| Method | Path | Result |
|---|---|---|
| GET | /summary/daily?month=2026-11&accountId= | days + month total |

```json
{ "month": "2026-11", "total": "54.30",
  "days": [{ "date": "2026-11-30", "pnl": "54.30", "tradeCount": 1, "wins": 1, "losses": 0 }] }
```

## Analytics
| Method | Path | Result |
|---|---|---|
| GET | /analytics/overview?accountId=&from=&to= | totals, winRate, profitFactor, avgWin, avgLoss, maxDrawdown, bestDay, worstDay |
| GET | /analytics/equity-curve?accountId=&from=&to= | `[{ "time", "equity" }]` |
| GET | /analytics/breakdown?by=session&accountId=&from=&to= | by = session, weekday, hour, setup |

`winRate` and `profitFactor` are null when undefined. A trade with several setup tags counts in each one.

## Risk
| Method | Path | Notes |
|---|---|---|
| POST | /risk/lot-size | accountBalance, riskPercent, entryPrice, stopLoss |
| GET | /risk/status?accountId= | today's loss and trade count against the limits |

```json
{ "lot": "0.20", "riskAmount": "100.00", "actualRisk": "100.00", "warning": null }
```

## Price
| Method | Path | Notes |
|---|---|---|
| GET | /price/latest | latest tick |
| GET | /price/candles?tf=5m&limit=500 | tf: 1m, 5m, 15m, 1h, 4h, 1d; limit up to 1000 |

WebSocket (STOMP) endpoint `/ws`, token in the `Authorization` header of `CONNECT`. Subscribe to `/topic/xauusd`:
```json
{ "symbol": "XAUUSD", "bid": "2650.10", "ask": "2650.40", "time": "2026-11-30T08:00:00.250Z", "stale": false }
```

## Later
- POST /import/csv (MT4/MT5)
- /alerts CRUD, delivered on `/user/queue/alerts`
- /billing, /admin
