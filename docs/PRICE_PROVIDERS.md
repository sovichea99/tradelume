# Price providers for XAU/USD

Task 3.1. Checked on 2026-11-30 in the providers' own documentation. Use case: one private user first, public later.
**Status: not chosen yet.**

| | OANDA v20 (demo account) | Tiingo (free Starter) | Twelve Data (free Basic) | gold-api.com |
|---|---|---|---|---|
| Cost | Free account | $0 | $0 | $0, no key |
| Gold | Not stated in the pages read | Yes; not stated per plan | No: commodities need Grow ($29) | Yes |
| Live bid/ask | Yes, streaming, up to 4 prices a second | Yes, WebSocket on every change | Streaming any symbol needs Pro ($99) | No: one price, REST only |
| Candles | S5 to monthly, bid/ask/mid, 5000 per request | 1 minute bars since 2020 | Up to 5000 per request | Not stated for free |
| Limits | 120 requests/s, 20 streams | 50 requests/hour, 1000/day, 1 GB/month | 8 requests/min, 800/day | No fixed limit; abuse is banned |
| License | API license shown at sign-up, not read | Own use only; no display to others; free plan may not store data | Basic is not for commercial use | Commercial use allowed; storing not addressed |
| Main risk | Not offered by every OANDA division | Bandwidth and the storage ban | Gold is not free | Cannot price demo trades fairly |

Ruled out: Finnhub and Massive (formerly Polygon), whose free limits could not be verified and whose individual plans forbid showing data to anyone else. Binance PAXG is a gold token, not XAU/USD: at the time of checking it was about 1% below gold-api.com (3627 and 3664).

## Recommendation
1. Private use: an OANDA demo account, if it lets you create an API token. It has bid/ask, all our timeframes and enough limits.
2. Otherwise: Tiingo free. Keep prices and candles in memory only.
3. Before anyone else uses the live chart or demo trading: a plan whose license allows display. Twelve Data Venture (from $149/month) is sold for that; Tiingo sells redistribution separately.

## Still to verify with a real account
- OANDA: API token and XAU_USD in the division of the user's country. OANDA Global Markets has no v20 API. Read the API license.
- Tiingo: the ticker for gold, gold on the free plan, whether 1 GB lasts a month, and whether saving a demo trade's fill price counts as storing data.

## Sources
- OANDA: https://developer.oanda.com/rest-live-v20/introduction/, /pricing-ep/, /development-guide/, /instrument-df/
- Tiingo: https://www.tiingo.com/products/forex-api, /documentation/websockets/forex, /about/pricing, /tos
- Twelve Data: https://twelvedata.com/pricing, /exchanges, /terms, https://support.twelvedata.com/en/articles/5335783-trial
- gold-api.com: https://gold-api.com/docs, /terms
- Finnhub: https://finnhub.io/terms-of-service. Massive: https://massive.com/legal/individuals-terms-of-service
