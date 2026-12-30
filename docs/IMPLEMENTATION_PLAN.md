# Neo Bank Platform — Backend Learning Implementation Plan

This document is the step-by-step implementation blueprint for every **not-yet-started** topic in [LEARNING_TOPICS.md](LEARNING_TOPICS.md) (Part B: **P0 → P4**, Topics 1–14). Each phase is mapped directly to **banking domain requirements**, exact **services/modules**, **PostgreSQL schema changes**, **REST APIs**, and **frontend (`neo-bank-ui`) changes**.

---

## Current Baseline (Already Implemented)

| Layer | Current State |
| :--- | :--- |
| **Account Service** (`neo-account-service`, `:8081`) | Accounts CRUD, batch create, status updates, deposit, withdraw, internal atomic transfer, ledger history (`account_db`). |
| **Transfer Service** (`neo-transfer-service`, `:8082`) | Synchronous transfer flow via `RestTemplate`, transfer listing/filtering, SQL summary (`transaction_db`). |
| **Shared Library** (`neo-common-lib`) | `JdbcHelper`, `SqlOrderValidator`, `PageRequest`/`PageResult`, `ApiResponse<T>`, `GlobalExceptionHandler`. |
| **Frontend** (`neo-bank-ui`, `:5173`) | Dashboard, Accounts, Account Detail & Ledger, Transfers, Vite dev proxy, service health indicator. |

---

## Phase Overview (Suggested Execution Order)

```mermaid
flowchart LR
    P0["P0: Login & Security\n(Topic 1)"] --> P1["P1: Banking Reliability\n(Topics 2-4)"]
    P1 --> P2["P2: Production Quality\n(Topics 5-8)"]
    P2 --> P3["P3: Distributed Systems\n(Topics 9-12)"]
    P3 --> P4["P4: Patterns & Ops\n(Topics 13-14)"]
```

| Priority | Topic # | Banking Capability | Primary Modules Affected |
| :--- | :--- | :--- | :--- |
| **P0** | 1 | Customer & Admin Login, Auth, RBAC & Account Ownership | `neo-common-lib`, `neo-account-service`, `neo-transfer-service`, `neo-bank-ui` |
| **P1** | 2 | Duplicate Transfer Protection (Idempotency) | `neo-transfer-service`, `neo-bank-ui` |
| **P1** | 3 | Double-Spending & Deadlock Prevention (DB Locking) | `neo-account-service` |
| **P1** | 4 | Resilient Service-to-Service Calls (`RestClient` + Resilience4j) | `neo-transfer-service` |
| **P2** | 5 | OpenAPI / Swagger Docs & API Versioning | `neo-account-service`, `neo-transfer-service` |
| **P2** | 6 | Audit Trail Correlation, Tracing & Bank KPI Metrics | `neo-common-lib`, both services |
| **P2** | 7 | Redis Caching for Read-Heavy Lookups | `neo-account-service`, `neo-transfer-service` |
| **P2** | 8 | Real-DB Integration & Contract Testing | All Java modules |
| **P3** | 9 | Async Transfer Alerts (`neo-notification-service` + Broker) | New service + `neo-transfer-service` |
| **P3** | 10 | Reliable Transfers (Transactional Outbox & Saga) | `neo-transfer-service`, `neo-account-service` |
| **P3** | 11 | API Gateway & Transfer Rate Limiting | New `neo-api-gateway` + `neo-bank-ui` |
| **P3** | 12 | Immutable Audit Log & Strict Double-Entry Bookkeeping | `neo-account-service`, `neo-transfer-service` |
| **P4** | 13 | Banking Design Patterns & Clean Architecture | `neo-account-service`, `neo-transfer-service` |
| **P4** | 14 | Docker, Compose, CI/CD, Secrets & DB Performance | Root repo + all services |

---

## P0 — Core Security (Start Here)

### 1. Login, Authentication & Authorization
**Banking Use Case**: Customers must sign in securely before viewing balances or moving money, and must only access accounts they own. Bank admins/support staff get separate permissions (e.g., freezing accounts, viewing all transfers).

- **Modules Touched**: `neo-common-lib`, `neo-account-service` (or a new `neo-auth-service`), `neo-transfer-service`, `neo-bank-ui`.
- **Database Changes (Liquibase SQL)**:
  - `users`: `id`, `email` (UNIQUE), `password_hash`, `full_name`, `role` (`CUSTOMER` / `ADMIN` / `SUPPORT`), `status` (`ACTIVE` / `LOCKED`), `failed_login_attempts`, `locked_until`, `created_at`, `updated_at`.
  - `refresh_tokens`: `id`, `user_id` (FK → `users.id`), `token_hash` (UNIQUE), `expires_at`, `revoked`, `created_at`.
  - `accounts`: add `user_id` column (owner linkage) with index `idx_accounts_user_id`.
- **Endpoints**:
  - `POST /api/v1/auth/register` — create customer with BCrypt/Argon2 password hash.
  - `POST /api/v1/auth/login` — verify password, enforce lockout after 5 failed attempts, return short-lived JWT `accessToken` + `refreshToken`.
  - `POST /api/v1/auth/refresh` — rotate refresh token and issue new access token.
  - `POST /api/v1/auth/logout` — revoke refresh token.
  - `GET /api/v1/auth/me` — return current authenticated user profile & role.
- **Implementation Steps**:
  1. Add `spring-boot-starter-security` and a JWT library (`jjwt` or `spring-security-oauth2-resource-server`).
  2. Build shared JWT verification filter & `CurrentUser` helper in `neo-common-lib`.
  3. Configure stateless `SecurityFilterChain` in both services (permit `/api/v1/auth/**` and `/actuator/health`; require auth for `/api/v1/**`).
  4. Enforce RBAC (`@PreAuthorize("hasRole('ADMIN')")` on batch account create & status freeze/close) and **account ownership checks** (verify `account.userId == currentUser.id` for `CUSTOMER`).
  5. Forward the `Authorization: Bearer <token>` header from `neo-transfer-service` → `neo-account-service`.
  6. Add proper `CorsConfigurationSource` allowing `http://localhost:5173`.
  7. In `neo-bank-ui`: add `/login` and `/register` pages, store token safely (or migrate to `HttpOnly` cookie), attach Bearer token in `src/api/client.ts`, handle `401` refresh/redirect, and show role-aware UI buttons.
- **Banking Risk Mitigated**: Unauthorized balance access, account takeover, privilege escalation, brute-force password guessing.
- **Verification**:
  - Unauthenticated call to `GET /api/v1/accounts` returns `401`.
  - `CUSTOMER` accessing another customer's account returns `403`.
  - `ADMIN` can freeze accounts and view all transfers.
  - Refresh rotation invalidates the old refresh token.

---

## P1 — Banking Reliability

### 2. Idempotency Keys & Safe Retries
**Banking Use Case**: If a user double-clicks "Send Transfer" or a mobile network drops after the server processes the transfer, retrying must **not** debit the customer twice.

- **Modules Touched**: `neo-transfer-service`, `neo-bank-ui`.
- **Database Changes (`transaction_db`)**:
  - `idempotency_keys`: `id`, `idempotency_key` (UNIQUE), `user_id`, `request_hash`, `response_status`, `response_body` (`JSONB`), `created_at`, `expires_at`.
- **Implementation Steps**:
  1. Require (or accept) an `Idempotency-Key` UUID header on `POST /api/v1/transfers`.
  2. Before creating a transfer, look up the key in `idempotency_keys`.
  3. If found with same `request_hash` → return stored response immediately without re-executing transfer.
  4. If found with different `request_hash` → return `409 Conflict`.
  5. Otherwise execute transfer, persist response in `idempotency_keys`, and add a scheduled cleanup job for expired keys (e.g., 24h TTL).
  6. In `neo-bank-ui`: generate `crypto.randomUUID()` per Transfer form submission and send as `Idempotency-Key`.
- **Banking Risk Mitigated**: Double-charging customers on network retries or double clicks.
- **Verification**: Replaying the exact same `POST /api/v1/transfers` with the same `Idempotency-Key` returns the same transfer ID and debits only once.

### 3. Concurrency Control & Double-Spending Prevention
**Banking Use Case**: Two simultaneous withdrawals or transfers from the same account must not both pass the balance check and push the account negative.

- **Modules Touched**: `neo-account-service`.
- **Database Changes (`account_db`)**:
  - Add `version BIGINT NOT NULL DEFAULT 0` to `accounts` (for optimistic locking comparison/practice).
- **Implementation Steps**:
  1. In `AccountRepository`, add `findByIdForUpdate(Long id)` using `SELECT ... FROM accounts WHERE id = ? FOR UPDATE`.
  2. In `AccountService.transferBetweenAccounts(...)`, always lock the **lower account ID first** (`Math.min(fromId, toId)` then `Math.max(fromId, toId)`) to prevent circular-wait **deadlocks** when A→B and B→A run simultaneously.
  3. Also implement an optimistic-lock variant for profile updates (`PUT /api/v1/accounts/{id}`) checking `version = ?` and returning `409 Conflict` if stale.
  4. Document PostgreSQL isolation levels (`READ COMMITTED` default vs. `REPEATABLE READ` / `SERIALIZABLE`) and test concurrent requests.
- **Banking Risk Mitigated**: Race conditions, double-spending, lost balance updates, deadlocks.
- **Verification**: Fire 10 parallel ₹1,000 withdrawal requests against a ₹3,000 account → exactly 3 succeed (`200`), 7 fail (`422`), final balance is `0.0000`.

### 4. Modern HTTP Clients & Resilience (`RestClient` + Resilience4j)
**Banking Use Case**: `neo-transfer-service` must handle slowness or transient outages in `neo-account-service` gracefully without hanging threads or cascading failures.

- **Modules Touched**: `neo-transfer-service`.
- **Implementation Steps**:
  1. Replace `RestTemplate` in `AccountClient` with Spring Framework 7 / Spring Boot 4 **`RestClient`** (fluent API, clean error status handlers via `.onStatus(...)`).
  2. Add `resilience4j-spring-boot3` / compatible Resilience4j starter (or programmatic `CircuitBreaker` + `Retry` + `TimeLimiter` decorators).
  3. Configure:
     - **Retry** only for safe/idempotent `GET` calls (with exponential backoff + jitter). Do **not** blindly retry non-idempotent `POST`s unless idempotency is active.
     - **Circuit Breaker** (e.g., 50% failure threshold, 30s open wait) returning `503 Service Unavailable` fast when `neo-account-service` is down.
     - Explicit connect/read timeouts.
- **Banking Risk Mitigated**: Thread exhaustion, cascading outages, blind retries causing duplicate debits.
- **Verification**: Stop `neo-account-service`, hit `POST /api/v1/transfers`, observe circuit opening and fast `503` fallback responses.

---

## P2 — Production Quality & Developer Experience

### 5. OpenAPI / Swagger Docs & API Versioning
**Banking Use Case**: Internal teams, QA, and partner fintech apps need accurate, interactive API specs for Accounts, Transfers, and Auth.

- **Modules Touched**: `neo-account-service`, `neo-transfer-service`.
- **Implementation Steps**:
  1. Add `springdoc-openapi-starter-webmvc-ui`.
  2. Annotate controllers/DTOs with `@Operation`, `@ApiResponses`, `@Schema`, and Bearer JWT security scheme.
  3. Expose `/swagger-ui.html` and `/v3/api-docs` (permitted in dev security profile).
  4. Document deprecation headers and URI versioning policy (`/api/v1/...` → `/api/v2/...`).
- **Verification**: Both services serve interactive Swagger UI with accurate schemas and try-it-out Bearer auth support.

### 6. Observability (Structured Logs, Tracing & Bank Metrics)
**Banking Use Case**: Support engineers must trace a failed transfer across services in seconds using a single correlation ID, and monitor transfer failure rates.

- **Modules Touched**: `neo-common-lib`, `neo-account-service`, `neo-transfer-service`.
- **Implementation Steps**:
  1. Add a servlet filter in `neo-common-lib` that reads/generates `X-Request-Id`, stores it in SLF4J **MDC**, and echoes it in response headers.
  2. Forward `X-Request-Id` / W3C `traceparent` header in `AccountClient`.
  3. Switch logs to structured JSON (Logback `logstash-logback-encoder` or Spring Boot structured logging).
  4. Add Micrometer custom business metrics:
     - `bank.transfers.total` (tagged by `status`: `COMPLETED`, `FAILED`)
     - `bank.transfers.amount.sum`
     - `bank.accounts.created.total`
  5. Expose `/actuator/prometheus` and add Kubernetes liveness/readiness probes.
  6. Optional: wire Prometheus + Grafana + Zipkin/Jaeger in Docker Compose (see Topic 14).
- **Verification**: One transfer request produces matching `traceId` / `requestId` logs in both service terminals and increments Micrometer counters.

### 7. Caching Patterns (Redis)
**Banking Use Case**: Frequently read metadata (account holder profile, transfer summary dashboard, exchange rates) can be served from Redis while keeping live balance checks authoritative from PostgreSQL.

- **Modules Touched**: `neo-account-service`, `neo-transfer-service`.
- **Implementation Steps**:
  1. Add `spring-boot-starter-data-redis` and run Redis via Docker.
  2. Implement **Cache-Aside** with explicit TTL (e.g., 5 min for account profile metadata, 30s for transfer summary).
  3. **Rule for Banking**: Always read balances directly from PostgreSQL for debit/withdraw/transfer decisions — never trust cached balances for money movement.
  4. Evict cache keys on `updateAccount`, `updateStatus`, and after transfer completion.
- **Verification**: Second `GET` hits Redis (logged cache hit); updating profile evicts and refreshes the cached entry.

### 8. Integration & Contract Testing
**Banking Use Case**: Banking SQL queries, Liquibase migrations, row locks, and error mappings must be verified against a real PostgreSQL instance — not only Mockito mocks.

- **Modules Touched**: `neo-common-lib`, `neo-account-service`, `neo-transfer-service`.
- **Implementation Steps**:
  1. Add **Testcontainers** (`org.testcontainers:postgresql`, `junit-jupiter`).
  2. Write `AccountRepositoryIT` verifying Liquibase runs cleanly, `CHECK (balance >= 0)` rejects negative balances, and `findAllPaged` filters/sorts correctly.
  3. Write `TransferFlowIT` using `@SpringBootTest`, `MockMvc`, and **WireMock** to stub `neo-account-service` responses (`200`, `422`, `503`).
  4. Add a concurrency integration test for Topic 3 verifying zero double-spending.
- **Verification**: `mvn verify` runs unit tests + Testcontainers integration tests and passes cleanly.

---

## P3 — Distributed Systems & Scale

### 9. Asynchronous Messaging & Event-Driven Architecture
**Banking Use Case**: Sending email/SMS receipts, updating analytics, or running fraud checks after a transfer should happen asynchronously so the customer doesn't wait for slow downstream systems.

- **Modules Touched**: `neo-transfer-service`, new `neo-notification-service`.
- **Implementation Steps**:
  1. Add **Kafka** or **RabbitMQ** locally via Docker Compose.
  2. Publish `TransferCompletedEvent` / `TransferFailedEvent` (JSON with `eventId`, `transferId`, `fromAccountId`, `toAccountId`, `amount`, `occurredAt`).
  3. Create `neo-notification-service` consuming events, logging/sending simulated email/SMS receipts.
  4. Implement **idempotent consumers** (track processed `eventId` in DB) and configure a **Dead Letter Queue (DLQ)** for poison messages.
- **Banking Risk Mitigated**: Blocking transfer APIs on email/SMS latency; losing customer notifications on service restarts.
- **Verification**: Completing a transfer emits an event, `neo-notification-service` logs the receipt, and re-delivering the same `eventId` is skipped safely.

### 10. Distributed Transactions (Transactional Outbox & Saga)
**Banking Use Case**: When a transfer completes in `transaction_db`, publishing the Kafka/RabbitMQ event must never be lost if the broker is temporarily down — and multi-step transfers (e.g., internal hold → external bank rail → settlement) must be able to compensate on failure.

- **Modules Touched**: `neo-transfer-service`, `neo-account-service`.
- **Database Changes (`transaction_db`)**:
  - `outbox_events`: `id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload` (`JSONB`), `status` (`PENDING` / `PUBLISHED` / `FAILED`), `created_at`, `published_at`.
- **Implementation Steps**:
  1. **Outbox Pattern**: Insert transfer status update **and** `outbox_events` row in the same `@Transactional` DB commit.
  2. Build a scheduled relay poller (`@Scheduled`) that picks up `PENDING` rows with `FOR UPDATE SKIP LOCKED`, publishes to broker, and marks `PUBLISHED`.
  3. **Saga Pattern** (for multi-step/external transfers): Model states (`INITIATED → FUNDS_RESERVED → EXTERNAL_SENT → COMPLETED` or `COMPENSATING → REVERSED`) with explicit reversal ledger entries if a downstream step fails.
- **Verification**: Stop the broker, complete a transfer (row saved as `PENDING` in `outbox_events`), restart broker → poller publishes automatically.

### 11. API Gateway & Rate Limiting
**Banking Use Case**: A single entry point simplifies frontend integration, centralizes JWT validation/CORS, and protects login and transfer endpoints from abuse/DoS.

- **Modules Touched**: new `neo-api-gateway`, `neo-bank-ui`.
- **Implementation Steps**:
  1. Create `neo-api-gateway` using **Spring Cloud Gateway** on port `8080`.
  2. Route `/api/v1/auth/**` & `/api/v1/accounts/**` → `:8081`, `/api/v1/transfers/**` → `:8082`.
  3. Centralize CORS and request logging headers (`X-Request-Id`).
  4. Add **Token Bucket Rate Limiting** (Redis-backed):
     - Strict limit on `/api/v1/auth/login` (e.g., 10 req/min per IP).
     - Moderate limit on `POST /api/v1/transfers` (e.g., 20 req/min per user).
     - Return `429 Too Many Requests` with `Retry-After` header.
  5. Point `neo-bank-ui` Vite proxy to `http://localhost:8080`.
- **Verification**: Bursting login requests past the limit returns HTTP `429`.

### 12. Audit Logging & Strict Double-Entry Bookkeeping
**Banking Use Case**: Banks must satisfy regulatory audits — every balance change must trace to balanced debit/credit pairs (no deleting/mutating history), and sensitive admin actions (freeze, close, profile edit) must be permanently recorded.

- **Modules Touched**: `neo-account-service`, `neo-transfer-service`.
- **Database Changes**:
  - `audit_logs`: `id`, `actor_user_id`, `actor_role`, `action`, `entity_type`, `entity_id`, `before_state` (`JSONB`), `after_state` (`JSONB`), `ip_address`, `created_at` (append-only, no `UPDATE`/`DELETE`).
  - Introduce a **Bank Cash / Settlement GL account** so deposits and withdrawals also produce balanced double-entry pairs (credit customer + debit settlement GL; vice versa for withdrawals).
  - Add a **reversal endpoint** (`POST /api/v1/transfers/{id}/reverse`) that writes compensating ledger entries instead of mutating past rows.
- **Verification**: Sum of all `CREDIT` amounts minus sum of all `DEBIT` amounts across the ledger reconciles to zero; every admin freeze creates an immutable `audit_logs` row.

---

## P4 — Architecture, Design Patterns & Operations

### 13. Core Banking Design Patterns & Clean Architecture
**Banking Use Case**: As banking products grow (Savings vs. Checking interest rules, Internal vs. NEFT/IMPS/UPI transfer rails), code must remain extensible without giant `if/else` blocks.

- **Modules Touched**: `neo-account-service`, `neo-transfer-service`.
- **Patterns to Implement**:
  - **Strategy Pattern**: `InterestPolicy` / `FeeCalculator` beans selected by `AccountType` (`SAVINGS`, `CHECKING`).
  - **Factory / Registry Pattern**: `TransferRailHandler` registry for `INTERNAL`, `NEFT`, `IMPS`, `UPI`.
  - **Decorator Pattern**: composable validation/logging/metrics wrappers around transfer execution.
  - **Mapper Pattern**: MapStruct or dedicated static mappers keeping `domain`, `dto`, and DB rows decoupled.
  - **Hexagonal (Ports & Adapters)** (exercise module): isolate domain rules from `JdbcTemplate` and HTTP clients using clean interfaces.
- **Verification**: Adding a new fee rule or transfer rail requires adding a new class without modifying existing transfer orchestration logic.

### 14. Containerization, CI/CD, Secrets & DB Performance
**Banking Use Case**: Any developer or CI runner should be able to build, test, and run the entire banking stack reproducibly with secure configuration and healthy database performance.

- **Files to Add / Update**:
  - Multi-stage `Dockerfile` for `neo-account-service`, `neo-transfer-service`, and `neo-bank-ui` (build with Vite → serve via Nginx with `/api` reverse proxy).
  - Root `docker-compose.yml`: PostgreSQL (`account_db` + `transaction_db`), Redis, Account Service, Transfer Service, Frontend (plus optional Kafka/RabbitMQ, Prometheus, Grafana).
  - `.github/workflows/ci.yml`: run `mvn test`, `npm run typecheck`, `npm run build`, and Docker image build checks on every PR.
  - `.env.example` documenting all environment variables (never commit real JWT secrets or DB passwords).
  - **DB Performance Notes**: capture `EXPLAIN ANALYZE` output for paginated account/ledger/transfer queries, verify index usage, and tune HikariCP `maximum-pool-size`.
- **Verification**: `docker compose up --build` starts the full stack and `http://localhost:5173` (or Nginx `:80`) works end-to-end without manual local installs.

---

## Tracking Progress

Use the checklist in [LEARNING_TOPICS.md](LEARNING_TOPICS.md) alongside this plan. Recommended first milestone: complete **Topic 1 (P0 — Login, JWT Auth, RBAC & Account Ownership)** across `neo-account-service`, `neo-transfer-service`, and `neo-bank-ui`.
