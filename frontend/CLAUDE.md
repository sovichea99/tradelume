# Frontend rules

- Server Components by default; `"use client"` only when needed
- API calls go through one typed client in `lib/api.ts`
- Server state with TanStack Query; forms with react-hook-form + zod
- Components in `components/<feature>/`; use shadcn/ui, no custom CSS files
- Chart component is client-only (dynamic import, `ssr: false`, called from a Client Component)
- Access token stays in memory; never in localStorage. The refresh token is an HttpOnly cookie
- Money arrives as strings: display them, do not do accounting arithmetic in the browser.
  Converting to `number` is fine for drawing charts and for live floating P/L, which is display only
- Show dates in the user's timezone from settings, not the browser's
- Never signal profit/loss by color alone; include the sign (+/-)
- One shared STOMP connection for the app, with reconnect and a visible "stale price" state
