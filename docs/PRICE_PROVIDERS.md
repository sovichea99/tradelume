# Price providers for XAU/USD

Task 3.1. Checked on 2026-11-30 in the providers' own documentation. Use case: one private user first, public later.
**Chosen for private use: Tiingo, free Starter plan.** Tested on 2026-11-30 with a real token: `GET https://api.tiingo.com/tiingo/fx/xauusd/top` returned bid 3627.78, ask 3627.88 and the current time.

| | OANDA v20 (demo account) | Tiingo (free Starter) | Twelve Data (free Basic) | gold-api.com |
|---|---|---|---|---|
| Cost | Free account | $0 | $0 | $0, no key |
| Gold | Not stated in the pages read | Yes, `xauusd` works on the free plan | No: commodities need Grow ($29) | Yes |
| Live bid/ask | Yes, streaming, up to 4 prices a second | Yes, WebSocket on every change | Streaming any symbol needs Pro ($99) | No: one price, REST only |
| Candles | S5 to monthly, bid/ask/mid, 5000 per request | 1 minute bars since 2020 | Up to 5000 per request | Not stated for free |
| Limits | 120 requests/s, 20 streams | 50 requests/hour, 1000/day, 1 GB/month | 8 requests/min, 800/day | No fixed limit; abuse is banned |
| License | API license shown at sign-up, not read | Own use only; no display to others; free plan may not store data | Basic is not for commercial use | Commercial use allowed; storing not addressed |
| Main risk | Not offered by every OANDA division | Bandwidth and the storage ban | Gold is not free | Cannot price demo trades fairly |

Ruled out: Finnhub and Massive (formerly Polygon), whose free limits could not be verified and whose individual plans forbid showing data to anyone else. Binance PAXG is a gold token, not XAU/USD.

Sources disagree: at 16:29:30 UTC Tiingo showed 3627.83 (mid) and gold-api.com 3653.30, which is 0.7% higher. It is not known which is right, or whether gold-api.com shows a futures price. Compare Tiingo with a broker before relying on it.

## Recommendation
1. Private use: Tiingo free. Keep prices and candles in memory only.
2. An OANDA demo account would have more generous limits, but oanda.com sends visitors from the user's network to its BVI site, and OANDA Global Markets has no v20 API.
3. Before anyone else uses the live chart or demo trading: a plan whose license allows display. Twelve Data Venture (from $149/month) is sold for that; Tiingo sells redistribution separately.

## Still to verify
- Tiingo: the WebSocket and candles with a free token, whether candles are bid or mid prices, whether 1 GB lasts a month, and whether saving a demo trade's fill price counts as storing data.

## Sources
- OANDA: https://developer.oanda.com/rest-live-v20/introduction/, /pricing-ep/, /development-guide/, /instrument-df/
- Tiingo: https://www.tiingo.com/products/forex-api, /documentation/websockets/forex, /about/pricing, /tos
- Twelve Data: https://twelvedata.com/pricing, /exchanges, /terms, https://support.twelvedata.com/en/articles/5335783-trial
- gold-api.com: https://gold-api.com/docs, /terms
- Finnhub: https://finnhub.io/terms-of-service. Massive: https://massive.com/legal/individuals-terms-of-service
