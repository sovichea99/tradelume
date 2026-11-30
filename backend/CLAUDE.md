# Backend rules

- Base package `com.goldtracker`. Package by feature: auth, user, account, trade, summary, analytics, risk, price, alert, billing, common
- Controller → Service → Repository; no business logic in controllers
- Validation with Jakarta annotations on request DTOs; DTOs are Java records
- Errors via `@RestControllerAdvice`, RFC 9457 `ProblemDetail` JSON (see `docs/API.md`)
- Use the modular Boot 4 starters (e.g. `spring-boot-starter-webmvc`), not the deprecated classic ones
- Jackson 3 (`tools.jackson`), not Jackson 2 (annotations stay in `com.fasterxml.jackson.annotation`)
- Spring Security 7 lambda DSL; JWT through Spring's OAuth2 resource server support, no hand-written JWT parsing
- Use Spring Framework 7 API versioning for `/api/v1`
- External HTTP calls use `@HttpExchange` interface clients, with timeouts
- BigDecimal: always pass a rounding mode to `divide`; compare with `compareTo`, not `equals`
- Inject `java.time.Clock`; never call `Instant.now()` directly in services
- Repository methods for user data take `userId` (e.g. `findByIdAndUserIdAndDeletedAtIsNull`)
- `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`
- Integration tests with Testcontainers (PostgreSQL), never H2; use `RestTestClient` for controllers
