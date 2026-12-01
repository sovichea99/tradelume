# API contract

Base path `/api/v1`. JSON. All endpoints need `Authorization: Bearer <token>` unless marked public.

## Conventions
- Decimals are strings (`"2650.50"`); timestamps are ISO-8601 UTC; ids are UUIDs
- Lists: `?page=0&size=20` → `{ "items": [], "page": 0, "size": 20, "total": 0 }`
- `accountId` is required on summary and analytics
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
| 403 | `REGISTRATION_CLOSED` | This server takes no new users |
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
- Register returns 409 for an email that is already registered. While registration is closed it returns 403 `REGISTRATION_CLOSED` for every valid body, whether the email is registered or not. Login returns the same 401 for an unknown email and a wrong password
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
| GET | /me/usage | plan limits and how much is used |
| GET / POST | /accounts | GET lists active accounts, oldest first, as a plain array; POST 201 |
| PUT / DELETE | /accounts/{id} | PUT replaces all fields; DELETE archives (204). An archived account is 404 |
| GET / POST | /tags | GET is a plain array by type and name; POST takes `type` and `name`, 201 |
| PUT / DELETE | /tags/{id} | PUT takes `name`; DELETE removes the tag from all trades (204) |

`/me` (PUT takes the same fields without `id`, `email` and `plan`):
```json
{ "id": "...", "email": "a@example.com", "displayName": "A", "plan": "FREE", "timezone": "Asia/Phnom_Penh",
  "dayCutoff": "17:00", "dailyLossLimit": "250.00", "maxTradesPerDay": 5 }
```
- `displayName` 1-100 characters; `timezone` is an IANA region such as `Asia/Phnom_Penh`, not an offset; `dayCutoff` is `HH:mm`
- Changing `timezone` or `dayCutoff` also moves all closed trades to their new trading date and rebuilds the daily summaries, all or nothing. A trade keeps its `version`
- `dailyLossLimit` is null for no limit, otherwise greater than 0; `maxTradesPerDay` is null or 1-1000

`/me/usage` (a `limit` of null means unlimited):
```json
{ "plan": "FREE", "tradesThisMonth": { "used": 12, "limit": 50 }, "personalAccounts": { "used": 1, "limit": 3 } }
```
- Trades count by the calendar month in the user's timezone in which they were added, also when deleted later. Demo trades do not count
- Personal accounts count while they are active. Demo accounts do not count
- Going over a limit is 403 `PLAN_LIMIT_REACHED`. Editing, closing and reopening a trade is always allowed

Tag (`type` is SETUP or MISTAKE and cannot be changed; `tradeCount` leaves out deleted trades):
```json
{ "id": "...", "type": "SETUP", "name": "Breakout", "tradeCount": 4 }
```
- `name` is 1-50 characters and unique per type, ignoring upper and lower case: otherwise 409. At most 100 tags: one more is 409
- Renaming or deleting a tag does not change the `version` of a trade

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
| GET | /trades | filters: accountId, status (OPEN/CLOSED), side, from, to, tagId |
| POST | /trades | 201 |
| GET / PUT / DELETE | /trades/{id} | PUT replaces all fields except the account and needs `version`; DELETE is soft (204) |
| POST / GET / DELETE | /trades/{id}/screenshot | see below |

Create request (omit `exitPrice` and `closedAt` for an open trade; send both to close it). PUT takes the same fields without `accountId`, plus `version`:
```json
{ "accountId": "...", "side": "BUY", "lot": "0.10", "entryPrice": "2650.00", "exitPrice": "2655.50",
  "stopLoss": "2645.00", "takeProfit": "2660.00", "fees": "0.70",
  "openedAt": "2026-11-30T08:00:00Z", "closedAt": "2026-11-30T09:15:00Z",
  "notes": "London breakout", "emotion": "calm", "rating": 4, "tagIds": ["..."] }
```
The response adds `id`, `symbol`, `status`, `pnl` (`"54.30"`, in the account's currency), `tradingDate`, `version`, `createdAt`, `hasScreenshot` and `tags` (`id`, `type`, `name`) instead of `tagIds`. A `pnl` or `tradingDate` sent by the client is ignored.

- `lot` 0.01-1000, at most 2 decimals. Prices are above 0, up to 1000000, at most 5 decimals. `fees` is -1000000 to 1000000 (default 0; negative is a credit), at most 5 decimals
- `openedAt` is from 2000-01-01 on and not in the future (one minute of clock difference is allowed); `closedAt` is not in the future and not before `openedAt`
- `tagIds` is optional, at most 10 of the user's own tags; others are a validation error. PUT replaces them, so leaving it out removes all
- `notes` up to 5000 characters, `emotion` up to 100, `rating` 1-5
- A closed trade can be edited, and reopened by leaving out `exitPrice` and `closedAt`
- Only PERSONAL accounts take typed trades: a DEMO `accountId` is a validation error
- Trades of an archived or DEMO account cannot be changed here: PUT and DELETE are 409
- An outdated `version` is 409

Screenshot: POST is multipart with one part named `file`, a PNG or JPEG up to 5 MB and 20 megapixels, and returns the trade (200). It replaces an earlier one. The server checks the content, not the name, and saves the image again without hidden data such as GPS. GET returns the image, or 404 without one. DELETE is 204, also without one. A screenshot does not change `version`. Deleting a trade deletes its screenshot.
- Not a readable PNG or JPEG, or too many pixels: 400 `VALIDATION_ERROR` on `file`. Over 5 MB: 413

List: newest `openedAt` first; `size` 1-100 (default 20). Without `accountId`, all active accounts; an archived account is listed when asked for. `from` and `to` are trading dates in 2000-2100. Open trades have no trading date, so `openedAt` is used for them with the same cutoff rule.

## Summary
| Method | Path | Result |
|---|---|---|
| GET | /summary/daily?accountId=&month=2026-11 | the month, and every day with closed trades |

```json
{ "accountId": "...", "currency": "USD", "month": "2026-11", "today": "2026-12-01",
  "total": "54.30", "tradeCount": 1, "wins": 1, "losses": 0, "winningDays": 1, "losingDays": 0,
  "days": [{ "date": "2026-11-30", "pnl": "54.30", "tradeCount": 1, "wins": 1, "losses": 0 }] }
```
- `accountId` is required, because dollars and cents cannot be added together. An archived account can be read
- `month` is 2000-01 to 2100-12; without it, the month of `today`. `today` is the current trading date of the user
- Days are in order; days without closed trades are left out. Amounts are in the account's currency

## Analytics
| Method | Path | Result |
|---|---|---|
| GET | /analytics/overview?accountId=&from=&to= | statistics of the closed trades |
| GET | /analytics/equity-curve?accountId=&from=&to= | the balance after each closed trade |
| GET | /analytics/breakdown?by=session&accountId=&from=&to= | by = session, weekday, hour, setup, mistake |

`accountId` is required; `from` and `to` are optional trading dates, both inclusive. Amounts are in the account's currency.
```json
{ "accountId": "...", "currency": "USD", "startBalance": "1000.00", "endBalance": "1054.30", "totalPnl": "54.30",
  "tradeCount": 3, "wins": 2, "losses": 1, "breakEven": 0, "winRate": "66.67", "profitFactor": "2.29",
  "avgWin": "48.20", "avgLoss": "-42.10", "maxDrawdown": { "amount": "42.10", "percent": "4.04" },
  "bestDay": { "date": "2026-11-30", "pnl": "54.30" }, "worstDay": { "date": "2026-11-27", "pnl": "-12.00" } }
```
- `startBalance` is the balance before the first trade of the range: the account's starting balance plus all earlier trades
- `winRate` is a percentage, null without wins and losses. `profitFactor` is null without losses. `avgWin`, `avgLoss`, `bestDay` and `worstDay` are null when there is nothing to show. `avgLoss` is negative
- `maxDrawdown` is the largest fall in money from an earlier peak of the range, starting at `startBalance`. `percent` is of that peak, null if the peak is not above 0. It can be over 100
- Rounded half up: percentages and profit factor to 2 decimals, averages to 5

```json
{ "accountId": "...", "currency": "USD", "startBalance": "1000.00",
  "points": [{ "time": "2026-11-30T09:15:00Z", "equity": "1054.30" }] }
```
At most 1000 points. With more trades, highs and lows are kept so that the shape stays right. Statistics always use every trade.

```json
{ "accountId": "...", "currency": "USD", "by": "setup",
  "groups": [{ "key": "<tag id>", "name": "Breakout", "tradeCount": 4, "wins": 3, "losses": 1, "breakEven": 0,
    "pnl": "54.30", "winRate": "75.00", "avgPnl": "13.575" }] }
```
- Groups without closed trades are left out. `winRate` and rounding are as in the overview; `avgPnl` is per closed trade
- `session` uses the opening time in UTC: ASIA 00-07, LONDON 07-13, NEW_YORK 13-21, OFF 21-24. `weekday` (MONDAY to SUNDAY) and `hour` (`00` to `23`) use the opening time in the user's timezone. These are in natural order, and `name` is null
- `setup` and `mistake` are ordered by `pnl`, the highest first. A trade with several tags counts in each one, so the groups can add up to more than the total. Trades without such a tag are a last group whose `key` and `name` are null

## Risk
| Method | Path | Notes |
|---|---|---|
| POST | /risk/lot-size | accountBalance, riskPercent, entryPrice, stopLoss |
| GET | /risk/status | today's loss and trade count against the limits |

Lot size: `POST /risk/lot-size` returns 200. It stores nothing.
```json
{ "accountBalance": "10000", "riskPercent": "1", "entryPrice": "2650.00", "stopLoss": "2645.00" }
```
```json
{ "lot": "0.20", "riskAmount": "100.00", "actualRisk": "100.00", "warnings": [] }
```
- `accountBalance` is above 0, up to 1000000000, at most 5 decimals. `riskPercent` is above 0, up to 100, at most 2 decimals. `entryPrice` and `stopLoss` follow the trade price rules. A `stopLoss` equal to `entryPrice` is a validation error on `stopLoss`
- There is no `accountId`: the formula is the same for dollar and cent accounts. A balance in cents gives cent lots and amounts in cents
- `riskAmount` = balance × riskPercent / 100, the most the user wants to lose. `lot` = riskAmount / (|entry - stopLoss| × 100), rounded down to 0.01. `actualRisk` = lot × |entry - stopLoss| × 100, what that lot loses at the stop; it is never above `riskAmount`. `riskAmount` and `actualRisk` are rounded half up to 2 decimals
- `warnings` is a list of codes, empty when there is nothing to warn about, in this order: `BELOW_MIN_LOT` (the lot is under 0.01: `lot` and `actualRisk` are `"0.00"`), `ABOVE_MAX_LOT` (the lot is over 1000: `lot` is `"1000.00"` and `actualRisk` uses it), `HIGH_RISK` (`riskPercent` is above 2; exactly 2 is not). Warnings inform; the result is still returned
- No plan limit applies

| accountBalance | riskPercent | entry / stopLoss | lot | riskAmount | actualRisk | warnings |
|---|---|---|---|---|---|---|
| 10000 | 1 | 2650.00 / 2645.00 | 0.20 | 100.00 | 100.00 | [] |
| 1000 | 1 | 2650.00 / 2647.00 | 0.03 | 10.00 | 9.00 | [] |
| 1000 | 1 | 2650.00 / 2653.00 | 0.03 | 10.00 | 9.00 | [] |
| 1000 | 2 | 2650.00 / 2645.00 | 0.04 | 20.00 | 20.00 | [] |
| 1000 | 3 | 2650.00 / 2645.00 | 0.06 | 30.00 | 30.00 | [HIGH_RISK] |
| 100 | 1 | 2650.00 / 2645.00 | 0.00 | 1.00 | 0.00 | [BELOW_MIN_LOT] |
| 1000000000 | 100 | 2650.00 / 2649.99 | 1000.00 | 1000000000.00 | 1000.00 | [ABOVE_MAX_LOT, HIGH_RISK] |

Risk status: `GET /risk/status` covers all personal accounts together, also archived ones, in dollars. Cents are divided by 100. Demo accounts do not count.
```json
{ "today": "2026-11-30", "nextDayAt": "2026-11-30T17:00:00Z", "pnl": "-210.00", "loss": "210.00",
  "dailyLossLimit": "250.00", "lossLevel": "NEAR", "tradesToday": 3, "maxTradesPerDay": 5, "tradesLevel": "OK" }
```
- `pnl` is the net P/L of trades closed today; `loss` is its loss, `0.00` after a net win. `tradesToday` counts trades opened today, also closed ones. Deleted trades do not count
- A level is OK, NEAR (from 80% of the limit) or REACHED (from 100%). Without a limit, the limit is null and the level is OK
- `today` is the current trading date, `nextDayAt` is when the next one starts. Limits inform and never block a trade

## Price
| Method | Path | Notes |
|---|---|---|
| GET | /price/latest | latest price and its status |
| GET | /price/candles?tf=5m&limit=500 | tf: 1m, 5m, 15m, 1h, 4h, 1d (required); limit 1-1000, default 500 |

WebSocket (STOMP) endpoint `/ws`, only from the site's own origin. `CONNECT` needs the access token in its `Authorization: Bearer` header. Clients only receive: `SUBSCRIBE` to `/topic/xauusd` is allowed, `SEND` and everything else is not. Read `GET /price/latest` first, because a message only comes when something changes.
- Refused frames get an `ERROR` frame whose `message` is `UNAUTHORIZED`, `FORBIDDEN` or `TOO_MANY_CONNECTIONS`, and the connection is closed
- When the access token expires the connection is closed with code 4401: refresh the token and connect again
- 5 connections per user. A connection must authenticate within 10 s. Heartbeats every 10 s both ways

Message:
```json
{ "symbol": "XAUUSD", "bid": "2650.10", "ask": "2650.40", "time": "2026-11-30T08:00:00.250Z", "status": "LIVE",
  "simulated": false, "candle": { "time": "2026-11-30T08:00:00Z", "open": "2649.80", "high": "2650.60", "low": "2649.70", "close": "2650.10" } }
```
`simulated` is true when the prices are made up (`PRICE_PROVIDER=fake`); the UI must say so. `candle` is the current 1 minute candle, built from every price and not only the sent ones. Merge it into the last candle of any timeframe: raise `high`, lower `low`, take `close`, or start a new candle. It is null until the first price.

`GET /price/candles` is an array of such candles, oldest first; the last one may still be open. `time` is the start of the candle in UTC, prices are bids. Times without prices (weekend, daily break) have no candle. After the status was STALE, load the candles again: missed ones are filled in. 503 `INTERNAL_ERROR` if the history cannot be loaded.
`GET /price/latest` returns the same. `status` is LIVE, STALE (no price for 15 s while the market is open) or CLOSED (no price, and the market is closed). `bid`, `ask` and `time` are null until the first price arrives. A message is sent when the price or the status changes, at most 4 a second.

## Later
- POST /import/csv (MT4/MT5)
- /alerts CRUD, delivered on `/user/queue/alerts`
- /billing, /admin
