---
description: Check the current diff against the project rules
---
Review the uncommitted changes (`git status`, `git diff HEAD`, and untracked files). Do not edit anything.

Check:
- **Isolation:** every query on user data filters by the authenticated user; no `userId` from the request
- **Money:** BigDecimal / NUMERIC only, explicit rounding, strings in JSON
- **Time:** UTC storage; trading date uses the user's timezone and cutoff
- **P/L:** calculated on the server; `daily_summaries` updated in the same transaction
- **API:** DTOs only, validation present, matches `docs/API.md`
- **Database:** new Flyway migration, no edited migrations, needed indexes exist
- **Security:** no secrets, auth required on new endpoints, no sensitive logging
- **Frontend:** API calls through `lib/api.ts`, loading/error/empty states handled
- **Tests:** services and user isolation covered
- **Dependencies:** nothing new without approval

Report by severity (blocker / should fix / minor) with file:line and a suggested fix. Say so if nothing is wrong.
