# Product Requirements

## Goal
Help traders record trades, see daily profit or loss, control risk and watch the live price in one place. XAU/USD is the first market, with more to follow. One user first; designed so other users can be added without a rewrite.

## What it is, and is not
- A journal for day trading. It never places real orders, holds money or connects to a broker.
- The market chart shows real-time prices.
- **Personal account:** trades made elsewhere, typed in by hand.
- **Demo account:** provided by us with virtual money. Users can open one now; buying and selling on the live chart comes later (see Later), and the app says so.
- A user creates their own demo account: 10 to 1,000 USD, or 1,000 to 10,000 cents, with leverage from 1:100 to 1:2000. One active demo account per currency.
- Both kinds can be a **dollar** account (USD) or a **cent** account (USC, 100 = 1 USD). 1 cent lot is 1/100 of a normal lot.

## MVP (Weeks 1-5)
| Area | Features |
|---|---|
| Auth | Register, login, refresh, logout |
| Account | Personal and demo accounts, each dollar or cent, with an account switcher |
| Trades | Create, edit, close, delete. Buy/sell, lot, entry, exit, SL, TP, fees, notes, screenshot |
| Live chart | Candlesticks, 1m/5m/15m/1h/4h/1D, current bid/ask, stale-price indicator |
| Daily P/L | Calendar with green/red days, daily total, monthly total |
| Dashboard | Equity curve, win rate, profit factor, average win/loss, max drawdown, best/worst day |
| Risk | Lot size calculator, daily loss limit, max trades per day, warning banner |
| Journal | Setup tags, mistake tags, emotion note, rating 1-5 |
| Analytics | P/L by session, weekday, hour and setup |
| Settings | Timezone, day cutoff time, risk limits |

## Later
- Demo trading: buy/sell at the live price with virtual money, close by hand, stop loss and take profit, reset the balance
- Goals: daily/monthly profit target with progress bar
- Alerts: price and daily loss limit
- MT4/MT5 CSV import, report export
- Entry/exit markers on the chart
- Email verification, password reset, Google login
- Free/Pro plans with Stripe, admin panel, public performance page
- More symbols (EUR/USD, BTC)

## Out of scope
- Real orders, real money, or connecting to a broker
- Trading signals or financial advice. The chart may mark patterns and, for the owner, the entry, stop and target that follow fixed ICT rules, marked as untested. Offering that to other users needs legal advice first
- Native mobile apps
- For the MVP: partial closes, pending orders, currencies other than USD and US cents

## Acceptance criteria
- A user can never read or change another user's data.
- Saving a closed trade updates the calendar and dashboard immediately.
- P/L matches a manual calculation to the cent.
- A day is assigned using the user's timezone and cutoff.
- Later: a demo trade is priced by the server only, and refused while the price is stale or the market is closed.
- A trade cannot be typed into a demo account by hand, or opened on the chart in a personal account.
- The same trade shows the same number in a dollar and a cent account, in its own unit (55.00 USD, 55.00 cents).
- Opening more browser tabs does not open more provider connections.
- When the feed stops, the UI shows that the price is stale.
- Risk warnings inform the user; they do not block logging a trade that already happened.

## Plans (build limit checks early, payments later)
| | Free | Pro |
|---|---|---|
| Trades per month | 50 | Unlimited |
| Personal accounts | 3 | 20 |
| History | 3 months (not built yet) | Unlimited |
| Analytics and import | Basic | Full |

The numbers are placeholders, kept in configuration.

## Open decisions
1. **Price provider:** Tiingo free plan while the app has one private user, see PRICE_PROVIDERS.md. The fake provider is used until task 3.7.
2. **Redistribution license:** check that the provider allows showing its prices to other users before launching publicly. Many free tiers do not. Demo trading depends on this too, because every user sees and trades on these prices.
