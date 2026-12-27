# Neo Bank Platform — Learning Topics

This guide lists the backend topics **actually implemented** in this sample application, mapped directly to the classes where you can read and practice them.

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
