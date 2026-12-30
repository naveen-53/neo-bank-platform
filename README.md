# Neo Bank Platform

A clean, runnable **Java 21 + Maven 3 + Spring Boot 4.0.11 + PostgreSQL + Liquibase (`.sql`) + `JdbcTemplate` + Lombok + `RestTemplate`** two-service banking application with a **React + TypeScript + Vite** frontend.

## Services & Architecture

| Module | Port | PostgreSQL Schema | Responsibility |
| :--- | :--- | :--- | :--- |
| `neo-common-lib` | — | — | Shared `JdbcHelper`, pagination, `SqlOrderValidator`, `ApiResponse<T>`, `GlobalExceptionHandler` |
| `neo-account-service` | `8081` | `accounts` | **User Management** (Add, View, Update, Delete) & **Account Management** (Create, View, Update, Close, internal balance adjust) |
| `neo-transaction-service` | `8082` | `transactions` | **Debit Management**, **Credit Management**, **Transaction Management** (View, History, Search, Reverse) |
| `neo-bank-ui` | `5173` | — | React + TypeScript + Vite + Tailwind CSS console |

## Prerequisites
- Java 21 & Maven 3.9+
- Node.js 20+ & npm
- Local PostgreSQL running on `localhost:5432` with database `neo-bank`

## 1. Prepare PostgreSQL Schemas
Connect to database `neo-bank` and ensure both schemas exist (run the `DROP` lines only when resetting from older tables):

```sql
-- Optional clean reset if older tables exist:
-- DROP SCHEMA IF EXISTS accounts CASCADE;
-- DROP SCHEMA IF EXISTS transactions CASCADE;

CREATE SCHEMA IF NOT EXISTS accounts;
CREATE SCHEMA IF NOT EXISTS transactions;
```

## 2. Build & Run Unit Tests
```powershell
mvn clean test
```

## 3. Start Backend Services
**Terminal 1 — Account & User Service (`8081`):**
```powershell
mvn spring-boot:run -pl neo-account-service
```

**Terminal 2 — Transaction Service (`8082`):**
```powershell
mvn spring-boot:run -pl neo-transaction-service
```

## 4. Start Frontend (`neo-bank-ui`)
```powershell
cd neo-bank-ui
npm install
npm run dev
```
Open `http://localhost:5173`.

## Environment Variables
| Variable | Default | Used By |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/neo-bank?currentSchema=accounts` / `transactions` | Both services |
| `DB_USERNAME` | `postgres` | Both services |
| `DB_PASSWORD` | `1234` | Both services |
| `SERVER_PORT` | `8081` / `8082` | Account / Transaction service |
| `ACCOUNT_SERVICE_URL` | `http://localhost:8081` | `neo-transaction-service` |

## Documentation
- [Functional Document](docs/FUNCTIONAL_DOCUMENT.md)
- [Learning Topics](docs/LEARNING_TOPICS.md)
- [Backend Learning Implementation Plan](docs/IMPLEMENTATION_PLAN.md)
