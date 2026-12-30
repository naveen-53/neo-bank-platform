# Neo Bank Platform — Code Walkthrough

This guide walks through the actual source code in `neo-bank-platform` so you can follow how Maven, Spring Boot 4, Liquibase SQL, `JdbcTemplate`, Lombok, and `RestTemplate` fit together end to end.

---

## 1. Project Layout & Module Dependency Order

```text
pom.xml                       (Parent POM: com.neo:neo-bank-platform)
├── neo-common-lib            (Shared library compiled first — no main() class)
├── neo-account-service       (Depends on neo-common-lib | Port 8081 | account_db)
└── neo-transfer-service      (Depends on neo-common-lib | Port 8082 | transaction_db)
```

- **Build order**: Maven reads `<modules>` in [pom.xml](../pom.xml) and builds `neo-common-lib` before the two services.
- **No direct Java dependency between services**: `neo-transfer-service` does **not** depend on `neo-account-service` in Maven. They talk strictly over HTTP using `RestTemplate`.

---

## 2. Parent POM & Lombok Setup (`pom.xml`)

In [pom.xml](../pom.xml):
- `<parent>` uses `spring-boot-starter-parent:4.0.11`, which manages compatible versions of Spring Framework 7, Liquibase, PostgreSQL driver, Lombok, JUnit 5, and Mockito.
- `<java.version>21</java.version>` and `<release>21</release>` target JDK 21.
- `<dependencyManagement>` declares `com.neo:neo-common-lib` once so child modules can include it without repeating `<version>`.
- `<pluginManagement>` configures `maven-compiler-plugin` with:
  - `<parameters>true</parameters>` so Spring MVC binds method parameter names reliably.
  - `<annotationProcessorPaths>` with `lombok` so `@Data`, `@Builder`, `@Slf4j`, and `@RequiredArgsConstructor` generate code cleanly on JDK 21.

---

## 3. Startup Sequence (Both Services)

When you start either service (`mvn spring-boot:run -pl neo-account-service` or `neo-transfer-service`):

1. **Component scanning across modules**
   - [AccountServiceApplication.java](../neo-account-service/src/main/java/com/neo/account/AccountServiceApplication.java):
     ```java
     @SpringBootApplication(scanBasePackages = {"com.neo.account", "com.neo.common"})
     ```
   - [TransferServiceApplication.java](../neo-transfer-service/src/main/java/com/neo/transfer/TransferServiceApplication.java):
     ```java
     @SpringBootApplication(scanBasePackages = {"com.neo.transfer", "com.neo.common"})
     ```
   - Including `"com.neo.common"` registers `JdbcHelper` and `GlobalExceptionHandler` as Spring beans automatically in both services.

2. **DataSource & HikariCP**
   - Spring Boot reads `application.yml`, creates a PostgreSQL `DataSource` (HikariCP pool size 10), and auto-configures `JdbcTemplate` and `NamedParameterJdbcTemplate`.

3. **Liquibase SQL migrations run automatically**
   - `spring.liquibase.change-log: classpath:db/changelog/db.changelog-master.xml`
   - Each `db.changelog-master.xml` includes two formatted `.sql` files in order:
     1. `sql/001-create-tables.sql` — creates tables, `CHECK` constraints, foreign keys, and indexes.
     2. `sql/002-seed-data.sql` — inserts initial sample data (`NEO-100001`..`NEO-100004` and opening ledger rows in `account_db`; 3 sample transfers in `transaction_db`).
   - Liquibase tracks what already ran inside the `databasechangelog` table so restarting a service never re-runs the same changeset.

---

## 4. Shared Library Walkthrough (`neo-common-lib`)

### 4.1 Reusable `JdbcTemplate` Methods — [JdbcHelper.java](../neo-common-lib/src/main/java/com/neo/common/db/JdbcHelper.java)
Injected into both `AccountRepository` and `TransferRepository` via `@RequiredArgsConstructor`. It wraps both `JdbcTemplate` (positional `?` parameters) and `NamedParameterJdbcTemplate` (named `:param` parameters):

| Method | Why It Exists |
| :--- | :--- |
| `queryList(sql, mapper, args...)` | Returns `List<T>` using positional `?` args. |
| `queryListNamed(sql, params, mapper)` | Returns `List<T>` using `:name` map params. |
| `queryOptional(sql, mapper, args...)` | Safely returns `Optional<T>` instead of throwing `EmptyResultDataAccessException`. |
| `queryOne(sql, mapper, msg, args...)` | Unwraps `queryOptional` or throws `ResourceNotFoundException` (HTTP `404`). |
| `queryForScalar(sql, type, args...)` | Fetches a single column value (`Long`, `String`, `BigDecimal`). |
| `count` / `exists` | Runs `COUNT(*)` and returns `long` / `boolean`. |
| `insertAndReturnKey(sql, params, keyColumn)` | Uses `GeneratedKeyHolder` with `new String[]{keyColumn}` to fetch PostgreSQL `BIGSERIAL` IDs cleanly. |
| `update` / `updateNamed` | Executes `INSERT` / `UPDATE` / `DELETE` returning affected row count. |
| `updateExpectingOne(sql, msg, args...)` | Throws `ResourceNotFoundException` if 0 rows were updated. |
| `batchUpdate(sql, items, paramSetter)` | Runs `BatchPreparedStatementSetter` for fast multi-row inserts. |
| `queryPaged(...)` | Appends safe `ORDER BY ... LIMIT :_limit OFFSET :_offset`, runs the data query and `COUNT(*)` query, and wraps results in `PageResult<T>`. |

### 4.2 Safe Pagination & Sorting
- [PageRequest.java](../neo-common-lib/src/main/java/com/neo/common/db/PageRequest.java): Java `record` that clamps negative `page` to `0`, enforces `MAX_SIZE = 100`, defaults `sortDir` to `"ASC"`, and calculates `offset()`.
- [SqlOrderValidator.java](../neo-common-lib/src/main/java/com/neo/common/db/SqlOrderValidator.java): SQL parameters (`?`) cannot bind column names, so `ORDER BY` must be concatenated. This class verifies the column exists in an explicit `Set<String>` allow-list (throwing `400 Bad Request` on unknown columns or SQL injection attempts) and restricts direction to `ASC` or `DESC`.
- [PageResult.java](../neo-common-lib/src/main/java/com/neo/common/db/PageResult.java): Java `record` holding `content`, `page`, `size`, `totalElements`, and calculated `totalPages`.

### 4.3 Uniform API Envelope & Global Errors
- [ApiResponse.java](../neo-common-lib/src/main/java/com/neo/common/dto/ApiResponse.java): Standard `{ success, message, data, timestamp }` JSON wrapper with static helpers `ok(...)` and `error(...)`.
- Exception hierarchy:
  - [BankException.java](../neo-common-lib/src/main/java/com/neo/common/error/BankException.java) carries an `HttpStatus`.
  - Subclasses map to exact statuses: `BadRequestException` (`400`), `ResourceNotFoundException` (`404`), `InsufficientFundsException` (`422`).
- [GlobalExceptionHandler.java](../neo-common-lib/src/main/java/com/neo/common/error/GlobalExceptionHandler.java): `@RestControllerAdvice` catches `BankException`, Bean Validation failures (`MethodArgumentNotValidException`), PostgreSQL unique constraint violations (`DuplicateKeyException` → `409`), malformed JSON (`HttpMessageNotReadableException`), and unexpected exceptions (`500`).

---

## 5. Request Trace 1: Create Account (`neo-account-service`)

Follow `POST http://localhost:8081/api/v1/accounts`:

1. **[AccountController.java](../neo-account-service/src/main/java/com/neo/account/web/AccountController.java)**
   - `@Valid @RequestBody CreateAccountRequest` triggers Jakarta validation (`@NotBlank`, `@Email`, `@NotNull`, `@DecimalMin`).
   - Calls `accountService.createAccount(request)` and wraps the result in `ApiResponse.ok("Account created", created)` with HTTP `201 Created`.
2. **[AccountService.java](../neo-account-service/src/main/java/com/neo/account/service/AccountService.java)**
   - Annotated with `@Transactional`, so inserting the account and its opening ledger entry happen atomically in `account_db`.
   - Normalizes money with `setScale(4, RoundingMode.HALF_UP)` to match `NUMERIC(19, 4)`.
   - Generates a unique account number (`NEO-` + 8 uppercase hex characters from `UUID`).
   - Calls `accountRepository.insert(account)` to get the generated `id`.
   - If `initialBalance > 0`, calls `recordLedger(id, "CREDIT", ...)` to write the opening row into `ledger_entries`.
   - Reloads the saved row with `requireAccount(id)` (so DB-generated timestamps `created_at` / `updated_at` are populated) and converts it via `AccountResponse.from(...)`.
3. **[AccountRepository.java](../neo-account-service/src/main/java/com/neo/account/repository/AccountRepository.java)**
   - Uses Java text blocks (`"""..."""`) for readable SQL and delegates execution to `jdbcHelper.insertAndReturnKey(...)` and `jdbcHelper.queryOptional(...)`.
4. **[AccountRowMappers.java](../neo-account-service/src/main/java/com/neo/account/dto/AccountRowMappers.java)**
   - Converts each JDBC `ResultSet` column (e.g. `account_number`, `balance`, `created_at`) into an `Account` or `LedgerEntry` object using Lombok `@Builder`.

### Other Notable Repository Patterns in `AccountRepository`
- **Batch insert**: `batchInsert(...)` passes a lambda setting `PreparedStatement` parameters to `jdbcHelper.batchUpdate(...)`.
- **Dynamic optional filters**: `findAllPaged(status, type, pageRequest)` builds `WHERE 1=1` and appends `:status` / `:type` conditions only when non-null before calling `jdbcHelper.queryPaged(...)`.

---

## 6. Request Trace 2: Synchronous Transfer Across Both Services

Follow `POST http://localhost:8082/api/v1/transfers`:

```text
Postman
  └─> TransferController.create()
        └─> TransferService.createTransfer()
              ├─ 1. Reject self-transfer (fromAccountId == toAccountId)
              ├─ 2. AccountClient.getAccount(fromId)  ──RestTemplate GET──>  account-service (:8081)
              ├─ 3. AccountClient.getAccount(toId)    ──RestTemplate GET──>  account-service (:8081)
              ├─ 4. TransferRepository.insert()       ──INSERT PENDING────>  transaction_db
              ├─ 5. AccountClient.executeTransfer()   ──RestTemplate POST─>  account-service (:8081)
              │        └─> AccountService.transferBetweenAccounts() [@Transactional]
              │              ├─ Check both accounts ACTIVE & balance >= amount
              │              ├─ UPDATE source balance & UPDATE destination balance
              │              ├─ INSERT DEBIT ledger row (source)
              │              └─ INSERT CREDIT ledger row (destination)
              └─ 6. TransferRepository.updateStatus() ──UPDATE COMPLETED──>  transaction_db
```

### How `RestTemplate` Is Configured & Used
1. **[RestTemplateConfig.java](../neo-transfer-service/src/main/java/com/neo/transfer/config/RestTemplateConfig.java)**
   - Creates a `@Bean RestTemplate` with `SimpleClientHttpRequestFactory` using connect (`3000ms`) and read (`5000ms`) timeouts from `application.yml`.
2. **[AccountClient.java](../neo-transfer-service/src/main/java/com/neo/transfer/client/AccountClient.java)**
   - Uses `restTemplate.exchange(...)` with `ParameterizedTypeReference<ApiResponse<AccountDto>>` so Java preserves generic type information at runtime when deserializing JSON.
   - Calls `POST /api/v1/accounts/transfer` with `HttpEntity<ExternalTransferPayload>`.
3. **[TransferRepository.java](../neo-transfer-service/src/main/java/com/neo/transfer/repository/TransferRepository.java)**
   - Also demonstrates an SQL aggregate query in `getSummary()`:
     ```sql
     SELECT status,
            COUNT(*) AS transfer_count,
            COALESCE(SUM(amount), 0) AS total_amount
     FROM transfers
     GROUP BY status
     ORDER BY status ASC
     ```

---

## 7. Error Flow Trace: Insufficient Funds During Transfer

Follow what happens when `fromAccountId=3` tries to send `999999.00`:

1. `TransferService` inserts the transfer row in `transaction_db` with status `PENDING`.
2. `AccountClient.executeTransfer(...)` calls `POST /api/v1/accounts/transfer` on `neo-account-service`.
3. `AccountService.transferBetweenAccounts(...)` sees `source.getBalance().compareTo(amount) < 0` and throws `InsufficientFundsException` (`422`).
4. Spring rolls back the `@Transactional` method in `account_db` (neither account balance nor ledger changes).
5. `GlobalExceptionHandler` in `neo-account-service` returns HTTP `422` with:
   ```json
   { "success": false, "message": "Insufficient funds in source account id: 3", ... }
   ```
6. `RestTemplate` throws `HttpStatusCodeException` inside `AccountClient`.
7. `AccountClient.translateHttpError(ex)` parses the `ApiResponse` message and re-throws `BankException(422, "Insufficient funds in source account id: 3")`.
8. `TransferService` catches `BankException`, updates the row in `transaction_db` to `FAILED` with `failure_reason`, and re-throws.
9. `GlobalExceptionHandler` in `neo-transfer-service` returns HTTP `422` to Postman.

*(If `neo-account-service` is stopped, `ResourceAccessException` is caught and converted to HTTP `503 Service Unavailable`.)*

---

## 8. How the Unit Tests Are Structured

All tests run fast with **no PostgreSQL required** by mocking collaborators with Mockito:

| Test File | What It Verifies |
| :--- | :--- |
| [SqlOrderValidatorTest.java](../neo-common-lib/src/test/java/com/neo/common/db/SqlOrderValidatorTest.java) | Default column fallback, allowed column sorting, rejecting SQL injection strings and bad directions. |
| [JdbcHelperTest.java](../neo-common-lib/src/test/java/com/neo/common/db/JdbcHelperTest.java) | `queryOptional`, `queryOne`, `updateExpectingOne`, and `queryPaged` behavior with mocked `JdbcTemplate` / `NamedParameterJdbcTemplate`. |
| [AccountServiceTest.java](../neo-account-service/src/test/java/com/neo/account/service/AccountServiceTest.java) | Insufficient funds withdrawal, frozen account rejection, and balanced debit/credit + 2 ledger inserts on internal transfer. |
| [TransferServiceTest.java](../neo-transfer-service/src/test/java/com/neo/transfer/service/TransferServiceTest.java) | Self-transfer rejection, `COMPLETED` status update on success, and `FAILED` status update when `AccountClient` throws. |

---

## 9. Suggested Reading Order for Exploring the Repo

1. [pom.xml](../pom.xml) → understand multi-module setup and Lombok compiler config.
2. [JdbcHelper.java](../neo-common-lib/src/main/java/com/neo/common/db/JdbcHelper.java) + [SqlOrderValidator.java](../neo-common-lib/src/main/java/com/neo/common/db/SqlOrderValidator.java).
3. `neo-account-service`: `001-create-tables.sql` → `002-seed-data.sql` → `AccountRowMappers` → `AccountRepository` → `AccountService` → `AccountController`.
4. `neo-transfer-service`: `001-create-tables.sql` → `RestTemplateConfig` → `AccountClient` → `TransferRepository` → `TransferService` → `TransferController`.
5. Import [postman/neo-bank-platform.postman_collection.json](postman/neo-bank-platform.postman_collection.json) and step through the requests while watching the `DEBUG` SQL logs in both service terminals.
