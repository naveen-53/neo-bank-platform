-- =============================================================================
-- Neo Bank Platform - Local PostgreSQL Database Initialization
-- Run this script once in pgAdmin Query Tool or psql as a superuser (postgres).
-- After creating the databases, start the Spring Boot services and Liquibase
-- will automatically run the SQL table creation and seed data scripts.
-- =============================================================================

-- Note: CREATE DATABASE cannot run inside a transaction block.
-- Run each statement separately if your SQL client wraps scripts in a TX.

CREATE DATABASE account_db;
CREATE DATABASE transaction_db;

-- Optional quick verification queries (run inside the respective database):
-- In account_db:
--   SELECT * FROM databasechangelog ORDER BY orderexecuted;
--   SELECT * FROM accounts ORDER BY id;
--   SELECT * FROM ledger_entries ORDER BY id;
--
-- In transaction_db:
--   SELECT * FROM databasechangelog ORDER BY orderexecuted;
--   SELECT * FROM transfers ORDER BY id;
