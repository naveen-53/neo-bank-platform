# Neo Bank Platform — Learning Topics

This guide has two parts:
1. **Part A — Already Implemented**: Backend topics currently built in this repo, mapped to the actual classes.
2. **Part B — Prioritized Learning Roadmap**: Backend topics and patterns to learn and implement next, ordered by priority (**starting with Login & Authentication**). See [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) for the full banking-focused implementation plan for every not-yet-started topic.

---

## Part A — Already Implemented in This Repo

## 1. Reusable `JdbcTemplate` Patterns (`com.neo.common.db`)
- **Centralized DB Helper (`JdbcHelper.java`)**:
  - `queryList` / `queryListNamed` — positional (`?`) vs named (`:param`) parameters
  - `queryOptional` — avoiding `EmptyResultDataAccessException`
  - `queryOne` — failing fast with `ResourceNotFoundException`
  - `queryForScalar` — fetching single column values
  - `count` / `exists` — lightweight existence checks
  - `insertAndReturnKey` — retrieving PostgreSQL generated primary keys via `GeneratedKeyHolder`
  - `update` / `updateNamed` / `updateExpectingOne` — safe row modification checks
  - `batchUpdate` — inserting multiple rows efficiently in one batch
  - `queryPaged` — server-side `LIMIT`/`OFFSET` pagination + total count query
- **Safe Dynamic Sorting (`SqlOrderValidator.java`)**: Allow-listing `ORDER BY` column names to prevent SQL injection.
- **Row Mapping (`AccountRowMappers.java`, `TransferRowMappers.java`)**: Reusable `RowMapper<T>` lambdas converting `ResultSet` rows into Java objects.
- **Aggregate Queries (`TransferRepository.getSummary`)**: SQL `GROUP BY`, `COUNT(*)`, and `COALESCE(SUM(amount), 0)`.

## 2. Liquibase with Formatted `.sql` Changelogs
- Master XML files (`db.changelog-master.xml`) referencing raw `.sql` scripts using `<include file="sql/..." relativeToChangelogFile="true"/>`.
- Separating DDL (`001-create-tables.sql`) from seed data (`002-seed-data.sql`).
- Using `--liquibase formatted sql`, `--changeset neo:...`, and `--rollback ...` headers.
- Checking applied scripts inside PostgreSQL via `SELECT * FROM databasechangelog;`.

## 3. Spring Boot 4 & Multi-Module Maven Basics
- **Parent POM (`pom.xml`)**: Managing Java 21, Spring Boot `4.0.11`, shared module versions, and `<pluginManagement>` in one place.
- **Modular Starters**: `spring-boot-starter-webmvc`, `spring-boot-starter-jdbc`, `spring-boot-starter-liquibase`, `spring-boot-starter-validation`, `spring-boot-starter-actuator`.
- **Shared Module (`neo-common-lib`)**: Reusing common classes across `neo-account-service` and `neo-transfer-service` via `scanBasePackages`.
- **Layered Architecture**: `web` (Controller) → `service` (Business logic & `@Transactional`) → `repository` (SQL via `JdbcHelper`) → `domain` / `dto`.
- **Global Error Handling (`GlobalExceptionHandler.java`)**: `@RestControllerAdvice` returning consistent `ApiResponse<T>` error bodies.
- **Bean Validation**: Jakarta annotations (`@NotNull`, `@NotBlank`, `@Email`, `@DecimalMin`, `@Size`) with `@Valid`.
- **Actuator Health**: `/actuator/health` for basic runtime checks.

## 4. Synchronous Service-to-Service Calls with `RestTemplate`
- **Configuration (`RestTemplateConfig.java`)**: Setting connect and read timeouts with `SimpleClientHttpRequestFactory`.
- **Client Wrapper (`AccountClient.java`)**: Using `restTemplate.exchange(...)` with `ParameterizedTypeReference<ApiResponse<AccountDto>>` to deserialize generic JSON envelopes.
- **Error Translation**: Catching `HttpClientErrorException.NotFound`, `HttpStatusCodeException`, and `ResourceAccessException` and translating them into `BankException`.
  - *Note*: In Spring Boot 4 / Spring Framework 7, `RestClient` is introduced as the newer fluent replacement for `RestTemplate` when you decide to explore it later.

## 5. Java 21 & Lombok Essentials
- **Java 21**: `record` (`PageRequest`, `PageResult`), text blocks (`"""..."""`) for readable SQL queries, `Optional`, `Stream`, `List.toList()`.
- **Lombok**: `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@RequiredArgsConstructor`, `@Slf4j`, `@Getter`.
- **Maven Compiler Setup**: Configuring Lombok under `<annotationProcessorPaths>` in `maven-compiler-plugin` so compilation works smoothly on JDK 21.

## 6. PostgreSQL Fundamentals
- Separate databases per service (`account_db`, `transaction_db`).
- Using `NUMERIC(19, 4)` (and Java `BigDecimal`) for monetary values instead of `double` / `float`.
- Constraints: `PRIMARY KEY`, `UNIQUE`, `FOREIGN KEY`, `CHECK (balance >= 0)`, `CHECK (amount > 0)`.
- Indexes for common filters and sorting (`status`, `account_id + created_at DESC`).
- Local transactions (`@Transactional`) so debit, credit, and both ledger entries succeed or roll back together.

## 7. Unit Testing Basics
- Testing `SqlOrderValidator` and `JdbcHelper` in `neo-common-lib`.
- Mocking repositories and `AccountClient` with Mockito in `AccountServiceTest` and `TransferServiceTest` (fast unit tests requiring no running database).

---

## Part B — Prioritized Backend Learning Roadmap (Next to Implement)

> Suggested order: tackle **P0 → P1 → P2 → P3 → P4**, building each topic directly into `neo-bank-platform` and `neo-bank-ui`.

### P0 — Start Here (Core Security)

#### 1. Login, Authentication & Authorization
*Build a dedicated `neo-auth-service` or add Spring Security to existing services, then wire login into `neo-bank-ui`.*
- **Spring Security 6/7 Architecture**: `SecurityFilterChain`, `AuthenticationManager`, `UserDetailsService`, stateless filter pipeline.
- **Registration & Password Security**: Hashing passwords with **BCrypt / Argon2** (never store plain-text passwords), email uniqueness checks, account lockout / brute-force protection.
- **Login & Token-Based Auth (JWT)**:
  - Issuing short-lived **Access Tokens** (`JWT` signed with RS256/HS256) and long-lived **Refresh Tokens** (stored hashed in DB, rotated on use).
  - Revocation / logout flow (refresh token blacklist or DB deletion).
  - Sending `Authorization: Bearer <token>` from `neo-bank-ui` and propagating the token across `neo-transfer-service` → `neo-account-service`.
- **Session vs. Stateless JWT**: Trade-offs, `HttpOnly` + `Secure` + `SameSite` cookies vs. `Authorization` header.
- **Role-Based Access Control (RBAC)**: Roles (`CUSTOMER`, `ADMIN`, `SUPPORT`), `@PreAuthorize`, endpoint-level rules, and **ownership checks** (a user can only view/transfer from their own accounts).
- **CORS & Security Headers**: Proper `CorsConfigurationSource`, CSRF considerations, HTTPS/TLS basics.
- **OAuth2 / OIDC (Next Level)**: Social/SSO login, Keycloak or Google Identity, resource server configuration.

---

### P1 — Critical for Banking Reliability

#### 2. Idempotency Keys & Safe Retries
- Handling duplicate `POST /api/v1/transfers` requests caused by double-clicks or network timeouts.
- Storing `Idempotency-Key` header + request hash + cached response in PostgreSQL (`UNIQUE` constraint).
- Returning the original response on retry instead of debiting twice.

#### 3. Concurrency Control & Double-Spending Prevention
- **Pessimistic Locking**: `SELECT ... FOR UPDATE` when debiting/crediting accounts (and locking accounts in consistent ID order to prevent **deadlocks**).
- **Optimistic Locking**: `version` column (`UPDATE ... SET version = version + 1 WHERE id = ? AND version = ?`).
- **Transaction Isolation Levels**: `READ COMMITTED` vs. `REPEATABLE READ` vs. `SERIALIZABLE` and anomalies (dirty reads, lost updates, phantom reads).

#### 4. Modern HTTP Clients & Resilience
- Migrating `RestTemplate` → **`RestClient`** (or `WebClient` / declarative `@HttpExchange` interfaces).
- **Timeouts, Retries with Exponential Backoff & Jitter**.
- **Circuit Breaker, Bulkhead & Fallback** using **Resilience4j** when `neo-account-service` is slow or down.

---

### P2 — Production Quality & Developer Experience

#### 5. API Documentation & Versioning
- **OpenAPI 3 / Swagger UI** (`springdoc-openapi`) generated from controllers and DTOs.
- API versioning strategies (URI `/api/v1/...`, header versioning) and backward compatibility.

#### 6. Observability (Logs, Metrics, Traces)
- **Structured JSON Logging** with MDC (`traceId`, `spanId`, `userId`, `requestId`) via a servlet filter.
- **Distributed Tracing**: Micrometer Tracing + OpenTelemetry + Zipkin/Jaeger (follow a request across `neo-transfer-service` → `neo-account-service`).
- **Metrics & Dashboards**: Micrometer + Prometheus + Grafana (JVM, HikariCP pool, HTTP latency p95/p99, transfer success/failure counters).
- **Health Probes**: Liveness vs. Readiness endpoints for Kubernetes/Docker.

#### 7. Caching Patterns (Redis)
- **Cache-Aside (Lazy Loading)** with TTL for read-heavy lookups (account profiles, transfer summary).
- **Cache Invalidation** on account updates/balance changes.
- Avoiding cache stampede and stale-read bugs in financial workflows.

#### 8. Integration & Contract Testing
- **Testcontainers** (real PostgreSQL + Liquibase migrations inside JUnit 5 tests).
- **`MockMvc` / `@SpringBootTest`** testing full HTTP → Security → Service → DB flows.
- **WireMock** to stub `neo-account-service` responses in `neo-transfer-service` tests.
- **Contract Testing** (Spring Cloud Contract / Pact) between services.

---

### P3 — Distributed Systems & Scale

#### 9. Asynchronous Messaging & Event-Driven Architecture
- Introducing **Kafka** or **RabbitMQ** for non-blocking side effects (e.g., sending email/SMS notifications after a transfer).
- **Producer / Consumer** basics, consumer groups, partitions, and message ordering.
- **Dead Letter Queue (DLQ)**, poisoned message handling, and idempotent consumers.

#### 10. Distributed Transactions (Outbox & Saga Patterns)
- Why 2PC is rarely used in microservices.
- **Transactional Outbox Pattern**: writing domain changes + an `outbox_events` row in the same DB transaction, then publishing reliably.
- **Saga Pattern**: Orchestration vs. Choreography with **compensating actions** (e.g., refund on failure).

#### 11. API Gateway & Rate Limiting
- **Spring Cloud Gateway** as a single entry point for `neo-bank-ui` (routing, JWT validation, centralized CORS).
- **Rate Limiting** (Token Bucket / Sliding Window via Bucket4j + Redis) to prevent abuse and protect transfer endpoints.

#### 12. Audit Logging & Double-Entry Accounting
- Immutable append-only `audit_logs` (who did what, when, IP, before/after state).
- Strict **double-entry bookkeeping** (debits always equal credits, reversal entries instead of `DELETE`/`UPDATE`).
- **Soft Deletes** and data retention rules.

---

### P4 — Architecture, Design Patterns & Operations

#### 13. Core Backend Design Patterns
- **Strategy Pattern**: different fee/interest calculations for `SAVINGS` vs. `CHECKING` accounts.
- **Factory Pattern**: creating transfer handlers by type (internal, NEFT, IMPS, UPI).
- **Decorator / Filter Chain**: logging, auth, rate-limiting wrappers.
- **Builder & DTO Mapping**: separating API models from domain/DB models (already started with Lombok `@Builder`).
- **Hexagonal / Ports & Adapters Architecture**: keeping business rules independent of frameworks and DB drivers.

#### 14. Containerization, CI/CD & Cloud Basics
- **Docker**: multi-stage `Dockerfile` for each Spring Boot service and `neo-bank-ui` (Nginx).
- **Docker Compose**: spinning up PostgreSQL, Redis, Account Service, Transfer Service, and UI with one command.
- **CI/CD (GitHub Actions)**: automated `mvn test`, `npm run build`, Docker image builds, and checks on PRs.
- **Secrets Management**: avoiding hard-coded DB/JWT secrets (env vars, Vault, cloud secret managers).
- **Database Performance Tuning**: reading `EXPLAIN ANALYZE`, composite indexes, connection pool sizing (HikariCP), N+1 prevention.

---

## Suggested Practice Checklist

- [ ] **P0**: Add `users` & `refresh_tokens` tables (Liquibase), Spring Security + JWT login API, and a Login page in `neo-bank-ui`.
- [ ] **P1**: Add `Idempotency-Key` support to `POST /api/v1/transfers`.
- [ ] **P1**: Add `SELECT ... FOR UPDATE` row locking (ordered by account ID) inside `transferBetweenAccounts`.
- [ ] **P1**: Replace `RestTemplate` with `RestClient` + Resilience4j retry/circuit breaker.
- [ ] **P2**: Add Swagger UI (`springdoc-openapi`) and `traceId` logging across both services.
- [ ] **P2**: Add one Testcontainers integration test per service.
- [ ] **P3**: Add a `neo-notification-service` consuming transfer events via Kafka/RabbitMQ with an Outbox table.
- [ ] **P4**: Add `Dockerfile`s and a root `docker-compose.yml` for the full stack.
