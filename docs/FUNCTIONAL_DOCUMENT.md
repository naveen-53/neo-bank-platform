# Neo Bank Platform — Functional Document

## 1. Purpose
Neo Bank Platform is a clean two-service banking application built with Java 21, Spring Boot 4, PostgreSQL (`neo-bank` DB with `accounts` and `transactions` schemas), Liquibase (`.sql`), `JdbcTemplate`, Lombok, and `RestTemplate`.

## 2. Services

| Service | Module | Port | Schema | Responsibilities |
| :--- | :--- | :--- | :--- | :--- |
| **Account Service** | `neo-account-service` | `8081` | `accounts` | Users & Profiles CRUD, Accounts CRUD + Close, internal balance adjustment |
| **Transaction Service** | `neo-transaction-service` | `8082` | `transactions` | Debit Management, Credit Management, Transaction History, Search, Reversals |
| **Shared Library** | `neo-common-lib` | — | — | `JdbcHelper`, pagination, `ApiResponse<T>`, `GlobalExceptionHandler` |

## 3. REST API Contract

### 1. User Management (`http://localhost:8081/api/v1/users`)
- `POST /api/v1/users` — Add user (`201`)
- `GET /api/v1/users/{id}` — View user
- `GET /api/v1/users` — List/search users (`search`, `status`, `page`, `size`)
- `PUT /api/v1/users/{id}` — Update user
- `DELETE /api/v1/users/{id}` — Delete user (`409` if accounts exist)

### 2. Account Management (`http://localhost:8081/api/v1/accounts`)
- `POST /api/v1/accounts` — Create account linked to `userId` (`201`)
- `GET /api/v1/accounts/{id}` — View account by ID
- `GET /api/v1/accounts/by-number/{accountNumber}` — View account by account number
- `GET /api/v1/accounts` — List accounts (`userId`, `status`, `type`, `page`, `size`)
- `PUT /api/v1/accounts/{id}` — Update account (`accountType`, `status`, `currency`)
- `POST /api/v1/accounts/{id}/close` — Close account
- `POST /api/v1/accounts/{id}/balance-adjust` — Internal endpoint used by `neo-transaction-service` (`DEBIT` / `CREDIT`)

### 3. Debit Management (`http://localhost:8082/api/v1/debits`)
- `POST /api/v1/debits` — Debit money (`201`)
- `GET /api/v1/debits/{id}` — View debit details
- `GET /api/v1/debits` — List debits (`accountId`, `status`, `page`, `size`)
- `PUT /api/v1/debits/{id}` — Update debit details (`description`, `referenceNumber`)
- `POST /api/v1/debits/{id}/reverse` — Reverse debit transaction (creates compensating `CREDIT`)

### 4. Credit Management (`http://localhost:8082/api/v1/credits`)
- `POST /api/v1/credits` — Credit money (`201`)
- `GET /api/v1/credits/{id}` — View credit details
- `GET /api/v1/credits` — List credits (`accountId`, `status`, `page`, `size`)
- `PUT /api/v1/credits/{id}` — Update credit details (`description`, `referenceNumber`)
- `POST /api/v1/credits/{id}/reverse` — Reverse credit transaction (creates compensating `DEBIT`)

### 5. Transaction Management (`http://localhost:8082/api/v1/transactions`)
- `GET /api/v1/transactions` — View all transactions (paged)
- `GET /api/v1/transactions/{id}` — View transaction by ID
- `GET /api/v1/transactions/history/{accountId}` — View account transaction history
- `GET /api/v1/transactions/search` — Search (`accountId`, `type`, `status`, `referenceNumber`, `keyword`, `minAmount`, `maxAmount`, `fromDate`, `toDate`)
- `POST /api/v1/transactions/{id}/reverse` — Reverse any `COMPLETED` transaction
- `GET /api/v1/transactions/summary` — Grouped totals by `transaction_type` and `status`
