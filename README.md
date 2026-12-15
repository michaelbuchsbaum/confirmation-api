# FX Confirmation API

A Spring Boot REST API where banks submit and query FX trade confirmations, secured with OAuth2.
It **hosts** the API: it validates access tokens from Keycloak, enforces scopes, and shows each bank
only its own data. Its partner project, [`counterparty-gateway`](../counterparty-gateway), **calls** it as Bank A.

| Service | Port | Role |
|---|---|---|
| Keycloak | 8080 | Authorization server: issues the tokens |
| **Confirmation API** (this project) | 8081 | OAuth2 resource server |
| Counterparty Gateway | 8082 | OAuth2 client (client credentials) |

Java 21, Spring Boot 4.2, Spring Security 7, Hibernate, H2, springdoc-openapi, Keycloak 26.

## Project layout

```
src/main/java/com/example/confirmations
├── ConfirmationApiApplication.java    entry point; turns on scheduling and @ConfigurationProperties
├── api/                               the HTTP contract
│   ├── ConfirmationController.java    the 5 endpoints; converts between records and the entity
│   ├── CreateConfirmationRequest.java POST body, with Bean Validation rules
│   ├── AmendConfirmationRequest.java  PATCH body: every field optional
│   ├── ConfirmationResponse.java      what one confirmation looks like in JSON
│   ├── ConfirmationPage.java          one page of results
│   └── CallerCounterparty.java        reads the bank from the token's "counterparty" claim
├── domain/                            the business rules
│   ├── Confirmation.java              JPA entity; amend() and cancel() enforce the status rules
│   ├── ConfirmationService.java       create (with idempotency), get, search, amend, cancel
│   ├── ConfirmationRepository.java    only counterparty-filtered queries exist
│   └── *Exception.java, enums
├── idempotency/                       Idempotency-Key support
│   ├── IdempotencyRecord.java         key -> request hash + confirmation id
│   ├── RequestHash.java               SHA-256 of the request
│   └── IdempotencyCleanup.java        deletes records older than 24 hours
├── error/ApiExceptionHandler.java     every error becomes Problem Details (RFC 9457)
├── config/
│   ├── SecurityConfig.java            JWT validation, scope rules, 401/403 bodies, filter order
│   ├── OpenApiConfig.java             Swagger UI title and the "Authorize" button
│   └── ChaosProperties / RateLimitProperties
└── web/
    ├── CorrelationIdFilter.java       X-Correlation-Id on every request and log line
    ├── RateLimitFilter.java           Week 4: N requests per client per minute, then 429
    └── ChaosFilter.java               Week 4: random 503 / 429 / slow responses when enabled
```

## Endpoints

All under `/api/v1/confirmations`. Every call needs `Authorization: Bearer <token>`.

| Method and path | Scope | Success | Errors |
|---|---|---|---|
| `POST /` + `Idempotency-Key` header | `confirmations:write` | 201 + `Location`; 200 for a repeat | 400 invalid, 409 trade already submitted, 422 key reused with a different body |
| `GET /{id}` | `confirmations:read` | 200 | 404 (also for another bank's ID) |
| `GET /?status=&tradeDate=&page=&size=&sort=` | `confirmations:read` | 200, one page | 400 bad filter or sort |
| `PATCH /{id}` (only the fields to change) | `confirmations:write` | 200 | 400, 404, 409 unless `RECEIVED` |
| `POST /{id}/cancel` | `confirmations:write` | 200 | 404, 409 if already cancelled |

No token or an invalid one: **401**. Valid token without the needed scope or `counterparty` claim: **403**.
Interactive docs: http://localhost:8081/swagger-ui.html (OpenAPI JSON at `/v3/api-docs`).

## Run it

1. **Start Keycloak** from this folder: `docker compose up -d keycloak`. It imports the
   `fx-confirmations` realm from `keycloak/realm-export.json`. Admin console: http://localhost:8080 (admin / admin).
2. **Open in IntelliJ:** File > Open > this folder's `pom.xml` > Open as Project. Set the SDK to 21.
   If IntelliJ asks to enable annotation processing (Lombok), say yes.
3. **Run `ConfirmationApiApplication`.** Check http://localhost:8081/actuator/health.
4. **Get the client secrets** from Keycloak: realm `fx-confirmations` > Clients > `bank-a-gateway` > Credentials,
   and the same for `bank-b-gateway`. You need them for Postman and the gateway.

Optional settings, as environment variables in the IntelliJ run configuration:

| Variable | Default | Purpose |
|---|---|---|
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/fx-confirmations` | Where tokens must come from |
| `H2_CONSOLE_ENABLED` | `false` | `true` opens http://localhost:8081/h2-console (JDBC URL `jdbc:h2:mem:confirmations`, user `sa`, no password) |
| `SHOW_SQL` | `false` | `true` prints every SQL statement |
| `CHAOS_ENABLED`, `CHAOS_ERROR_RATE` | `false`, `0.2` | Week 4 failure injection |
| `RATE_LIMIT_PER_MINUTE` | `60` | Requests per client per minute; `0` turns it off |

## Test it

### 1. Automated tests

Run `./mvnw verify` (or right-click `src/test/java` > Run 'All Tests' in IntelliJ). Read them as a specification:

| Test class | What it proves |
|---|---|
| `ConfirmationTest` | The entity's rules, with no Spring at all: status transitions, value date check |
| `ConfirmationRepositoryTest` | `@DataJpaTest`: mappings, the unique constraint, counterparty filtering, `@Version` |
| `ConfirmationApiTest` | Every endpoint through HTTP with fake tokens (`jwt()`): status codes, idempotency, validation errors, 401/403/404 |
| `RateLimitAndChaosTest` | The Week 4 filters, each with its own settings |
| `KeycloakIntegrationTest` | Real tokens from a real Keycloak in Docker (Testcontainers). Skipped when Docker isn't running |

### 2. By hand with Postman

1. Import `postman/fx-confirmations.postman_collection.json`.
2. Open the collection's **Variables** tab and set the **current value** of `bankAClientSecret` and
   `bankBClientSecret`. Current values stay on your machine.
3. Run the folders in order, one request at a time, and read each response. Each request has a test
   that checks the expected status. You can also use **Run collection** to run them all.

| Folder | What to look at |
|---|---|
| 1. Tokens | Paste a token into a JWT decoder: find `iss`, `aud`, `scope`, `azp`, `counterparty`, `exp` |
| 2. Create and idempotency | 201 with `Location`; the retry returns 200 with the **same** `id`; changed body: 422; same trade, new key: 409 |
| 3. Read | Paging fields in the list response; try `sort=notional,asc` |
| 4. Amend and cancel | `updatedAt` changes; after cancelling, both actions return 409 |
| 5. Security | No token: 401 with `WWW-Authenticate`; Bank B gets 404 for Bank A's record, not 403 |

Every response has an `X-Correlation-Id` header. Find that ID in the IntelliJ console to see the request's log lines.

### 3. Swagger UI

Open http://localhost:8081/swagger-ui.html, click **Authorize**, paste a token from Postman (without "Bearer"),
then use **Try it out** on any endpoint.

### 4. Chaos and rate limits (Week 4)

Set `CHAOS_ENABLED=true` and `RATE_LIMIT_PER_MINUTE=10`, restart, then run the gateway. Its log shows
retries, waits for `Retry-After` and timeouts, and every confirmation still arrives exactly once. Check with
`GET /api/v1/confirmations?size=100`: 20 confirmations, no duplicates.

### 5. The whole system in Docker (Week 4)

1. In this project and in `counterparty-gateway`, run `./mvnw spring-boot:build-image`.
2. `docker compose down` (if Keycloak is running), then copy `.env.example` to `.env`.
3. `docker compose up -d keycloak`, copy the new `bank-a-gateway` secret into `.env`.
4. `docker compose up`. Watch the gateway send its 20 confirmations.

Read the comments in `docker-compose.yml` about the **issuer mismatch**: inside Docker, Keycloak is
`keycloak:8080`, but tokens must say `localhost:8080`. `KC_HOSTNAME` fixes the issuer, and the API fetches keys
from `keycloak:8080` separately. If tokens are rejected with 401 only in Docker, this is where to look.

### 6. A person logging in: authorization code with PKCE (Week 4)

The realm already has the public `ops-console` client (PKCE S256) and a mapper from a user attribute to the
`counterparty` claim. In the Keycloak admin console:

1. Realm settings > General > **Unmanaged attributes**: Enabled, and Save.
2. Users > Add user `analyst1`. On the Credentials tab, set a password (temporary off).
3. On the user's Attributes tab, add `counterparty` = `BANK_A`.

In Postman, on any request, set Authorization to **OAuth 2.0**, grant type **Authorization Code (With PKCE)**,
auth URL `http://localhost:8080/realms/fx-confirmations/protocol/openid-connect/auth`, token URL as above,
client ID `ops-console`, callback URL `https://oauth.pstmn.io/v1/callback`, and tick **Authorize using browser**.
Log in as `analyst1`. The token reads Bank A's confirmations; writing returns 403 (read scope only).

## Design decisions

- **Counterparty from the token, never the body.** A bank can't submit or read as another bank.
- **404, not 403, for another bank's record,** so callers can't discover which IDs exist.
- **The repository extends the bare `Repository`.** Only counterparty-filtered queries exist, so a careless
  `findAll()` can't leak data.
- **Idempotency keys are scoped per bank** and stored with a hash of the body. A repeat returns the original
  with 200; the same key with a different body is a client bug (422). Keys expire after 24 hours.
- **The entity has no setters.** `amend()` and `cancel()` hold the status rules, so they can't be skipped.
- **`BigDecimal` for money** with fixed scale (2 for notional, 8 for rate). Never `double`.
- **Optimistic locking (`@Version`).** Two concurrent changes give one of them a 409 instead of a lost update.
- **Problem Details everywhere,** with status codes chosen from our own exception types.

## What I'd do next

Postgres with Flyway migrations instead of H2 and `ddl-auto`; matching Bank A's and Bank B's confirmations
(`MATCHED` / `DISPUTED`); webhooks to push status changes; `ETag` / `If-Match` for safe concurrent edits;
a shared rate limiter (Redis) for several instances; FAPI 2.0 and mutual TLS for client authentication.
