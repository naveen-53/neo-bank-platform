# Neo Bank Platform

A clean, runnable **Java 21 + Maven 3 + Spring Boot 4.0.11 + PostgreSQL + Liquibase (`.sql`) + `JdbcTemplate` + Lombok + `RestTemplate`** two-service banking sample application under `com.neo.*`.

## Project Structure

```text
.
├── pom.xml                                        # Parent POM (com.neo:neo-bank-platform)
├── sql/init-databases.sql                         # One-time PostgreSQL DB creation script
├── postman/neo-bank-platform.postman_collection.json
├── FUNCTIONAL_DOCUMENT.md                         # Functional spec & API contracts
├── LEARNING_TOPICS.md                             # Topics implemented in this repo
├── neo-common-lib/                                # Reusable JdbcHelper, pagination, ApiResponse, errors
├── neo-account-service/                           # Port 8081 | DB: account_db | Liquibase SQL
└── neo-transfer-service/                          # Port 8082 | DB: transaction_db | RestTemplate + Liquibase SQL
```

## Prerequisites
- Java 21
- Maven 3.9+
- Local PostgreSQL running on `localhost:5432`
- Postman (optional, to test the included collection)

## 1. Initialize PostgreSQL Databases
Run the statements in [sql/init-databases.sql](sql/init-databases.sql) once in pgAdmin or `psql`:

```sql
CREATE DATABASE account_db;
CREATE DATABASE transaction_db;
```

## 2. Build & Run Unit Tests
From the project root:

```powershell
mvn clean test
```

## 3. Configure Database Credentials (Optional)
Both services default to `postgres` / `postgres` on `localhost:5432`. Override using environment variables if your local password differs:

```powershell
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your_password"
```

## 4. Start Both Services
Open two terminals in the project root:

**Terminal 1 — Account Service (`8081`):**
```powershell
mvn spring-boot:run -pl neo-account-service
```

**Terminal 2 — Transfer Service (`8082`):**
```powershell
mvn spring-boot:run -pl neo-transfer-service
```

On startup, **Liquibase** automatically executes the `.sql` scripts inside each service's `src/main/resources/db/changelog/sql/`:
- `001-create-tables.sql` (creates tables & indexes)
- `002-seed-data.sql` (inserts sample accounts, ledger entries, and transfers)

## 5. Test with Postman
Import [postman/neo-bank-platform.postman_collection.json](postman/neo-bank-platform.postman_collection.json) into Postman:
1. Run **Account Service → List Accounts (Paged)** to verify the seeded accounts (`NEO-100001` .. `NEO-100004`).
2. Run **Transfer Service → Create Transfer (Sync via RestTemplate)** to move funds from Account `1` to Account `2`.
3. Run **Account Service → Get Account Ledger** to confirm both `DEBIT` and `CREDIT` entries were created.
4. Run **Transfer Service → Transfer Summary** to view the SQL `GROUP BY status` result.

## Environment Variables Reference

| Variable | Default | Used By |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/account_db` / `transaction_db` | Both services |
| `DB_USERNAME` | `postgres` | Both services |
| `DB_PASSWORD` | `postgres` | Both services |
| `SERVER_PORT` | `8081` / `8082` | Account / Transfer service |
| `ACCOUNT_SERVICE_URL` | `http://localhost:8081` | `neo-transfer-service` |
