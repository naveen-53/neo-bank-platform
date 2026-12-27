# Neo Bank Platform — Functional Document

## 1. Purpose
Neo Bank Platform is a simple, two-service banking sample application built with Java 21, Maven 3, Spring Boot 4, PostgreSQL, Liquibase (`.sql` changelogs), `JdbcTemplate`, Lombok, and `RestTemplate`. It provides clean baseline banking APIs for accounts, ledger entries, and synchronous account-to-account transfers.

## 2. System Overview

| Service | Module | Package | Port | Database |
| :--- | :--- | :--- | :--- | :--- |
| **Account Service** | `neo-account-service` | `com.neo.account.*` | `8081` | `account_db` |
| **Transfer Service** | `neo-transfer-service` | `com.neo.transfer.*` | `8082` | `transaction_db` |
| **Shared Library** | `neo-common-lib` | `com.neo.common.*` | — | — |

Communication between `neo-transfer-service` and `neo-account-service` is **synchronous HTTP using `RestTemplate`**.

## 3. Core Features & Business Rules

### 3.1 Account Management (`neo-account-service`)
- **Create Account**: Generates a unique `NEO-XXXXXXXX` account number, defaults currency to `INR`, sets status to `ACTIVE`, and inserts an opening `CREDIT` ledger entry when `initialBalance > 0`.
- **Batch Create Accounts**: Inserts multiple accounts in one batch call using `JdbcTemplate.batchUpdate`.
- **View / Search Accounts**: Fetch by numeric `id`, by `accountNumber`, or paginated list with optional `status` and `type` filters and safe allow-listed sorting.
- **Update Account**: Updates `holderName` and `email`.
- **Update Status**: Transitions account status among `ACTIVE`, `FROZEN`, and `CLOSED`.
- **Deposit**: Allowed only when account status is `ACTIVE`. Increases balance and writes a `CREDIT` row in `ledger_entries`.
- **Withdraw**: Allowed only when account status is `ACTIVE` and `balance >= amount`. Decreases balance and writes a `DEBIT` row in `ledger_entries`.
- **Internal Atomic Transfer**: Used by `neo-transfer-service`. Debits source account, credits destination account, and writes both `DEBIT` and `CREDIT` ledger entries inside one database transaction (`@Transactional`).
- **Ledger History**: Returns paginated credit/debit history for an account.

### 3.2 Money Transfers (`neo-transfer-service`)
- **Initiate Transfer (Sync Flow)**:
  1. Validates `fromAccountId != toAccountId` and `amount > 0`.
  2. Calls `neo-account-service` `GET /api/v1/accounts/{id}` via `RestTemplate` for both source and destination accounts.
  3. Inserts a row into `transfers` with status `PENDING`.
  4. Calls `neo-account-service` `POST /api/v1/accounts/transfer` via `RestTemplate`.
  5. On success, updates the transfer record to `COMPLETED`.
  6. On failure (e.g., insufficient funds, frozen account, service unreachable), updates the transfer record to `FAILED` with `failure_reason` and returns the error response.
- **Transfer Lookup & Filtering**: Fetch by `id` or list paginated with optional `status` and `fromAccountId` filters.
- **Transfer Summary**: Returns count and total amount grouped by `status` (`COMPLETED`, `FAILED`, `PENDING`).

## 4. Database Schema & Seed Data (Liquibase SQL)

Both services use **Liquibase** with formatted `.sql` files referenced from `src/main/resources/db/changelog/db.changelog-master.xml`. Tables and seed rows are created automatically when each service starts.

### `account_db`
- `accounts`: `id`, `account_number` (UNIQUE), `holder_name`, `email`, `account_type` (`SAVINGS` / `CHECKING`), `status` (`ACTIVE` / `FROZEN` / `CLOSED`), `balance NUMERIC(19,4)` (`>= 0`), `currency`, `created_at`, `updated_at`
- `ledger_entries`: `id`, `account_id` (FK → `accounts.id`), `entry_type` (`DEBIT` / `CREDIT`), `amount NUMERIC(19,4)` (`> 0`), `balance_after NUMERIC(19,4)`, `description`, `created_at`
- **Seed Data (`002-seed-data.sql`)**:
  - `NEO-100001` — Aarav Sharma (`SAVINGS`, `ACTIVE`, `25000.0000 INR`)
  - `NEO-100002` — Diya Patel (`CHECKING`, `ACTIVE`, `15000.0000 INR`)
  - `NEO-100003` — Rohan Verma (`SAVINGS`, `ACTIVE`, `5000.0000 INR`)
  - `NEO-100004` — Meera Nair (`CHECKING`, `FROZEN`, `2000.0000 INR`)
  - Opening `CREDIT` ledger entries for each seeded account.

### `transaction_db`
- `transfers`: `id`, `from_account_id`, `to_account_id`, `amount NUMERIC(19,4)` (`> 0`), `currency`, `description`, `status` (`PENDING` / `COMPLETED` / `FAILED`), `failure_reason`, `created_at`, `updated_at`
- **Seed Data (`002-seed-data.sql`)**:
  - 2 `COMPLETED` sample transfers (`1 -> 2` for `1000.00`, `2 -> 3` for `500.00`)
  - 1 `FAILED` sample transfer (`3 -> 4` for `250.00`, reason: `Destination account is FROZEN`)

## 5. REST API Contract

All endpoints return the standard `ApiResponse<T>` envelope:

```json
{
  "success": true,
  "message": "OK",
  "data": { ... },
  "timestamp": "2026-12-27T05:00:00Z"
}
```

### Account Service (`http://localhost:8081`)

| Method | Endpoint | Description | Success Code |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/accounts` | Create a new account | `201` |
| `POST` | `/api/v1/accounts/batch` | Batch create multiple accounts | `201` |
| `GET` | `/api/v1/accounts/{id}` | Get account by ID | `200` |
| `GET` | `/api/v1/accounts/by-number/{accountNumber}` | Get account by account number | `200` |
| `GET` | `/api/v1/accounts` | Paginated list (`status`, `type`, `page`, `size`, `sortBy`, `sortDir`) | `200` |
| `PUT` | `/api/v1/accounts/{id}` | Update holder name and email | `200` |
| `PATCH` | `/api/v1/accounts/{id}/status` | Update status (`ACTIVE`, `FROZEN`, `CLOSED`) | `200` |
| `POST` | `/api/v1/accounts/{id}/deposit` | Deposit funds | `200` |
| `POST` | `/api/v1/accounts/{id}/withdraw` | Withdraw funds | `200` |
| `POST` | `/api/v1/accounts/transfer` | Atomic internal transfer (used by Transfer Service) | `200` |
| `GET` | `/api/v1/accounts/{id}/ledger` | Paginated ledger entries | `200` |
| `GET` | `/actuator/health` | Service health status | `200` |

### Transfer Service (`http://localhost:8082`)

| Method | Endpoint | Description | Success Code |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/transfers` | Initiate synchronous fund transfer | `201` |
| `GET` | `/api/v1/transfers/{id}` | Get transfer by ID | `200` |
| `GET` | `/api/v1/transfers` | Paginated list (`status`, `fromAccountId`, `page`, `size`, `sortBy`, `sortDir`) | `200` |
| `GET` | `/api/v1/transfers/summary` | Count & total amount grouped by status | `200` |
| `GET` | `/actuator/health` | Service health status | `200` |

## 6. Error Handling

| HTTP Status | Cause |
| :--- | :--- |
| `400 Bad Request` | Validation failure, self-transfer, inactive/frozen account, unsupported sort column |
| `404 Not Found` | Account or transfer ID not found |
| `409 Conflict` | Duplicate unique value (e.g., duplicate `account_number`) |
| `422 Unprocessable Entity` | Insufficient funds for withdrawal or transfer |
| `503 Service Unavailable` | `neo-account-service` unreachable from `neo-transfer-service` |
| `500 Internal Server Error` | Unexpected server error |

## 7. Out of Scope (Current Version)
The following capabilities are intentionally excluded from this baseline version:
- Authentication / authorization
- Asynchronous messaging or message brokers
- Idempotency keys and retry/outbox workflows
- Multi-instance clustering or load balancing
