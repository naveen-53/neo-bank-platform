--liquibase formatted sql

--changeset neo:001-create-accounts-table
CREATE TABLE IF NOT EXISTS accounts (
    id              BIGSERIAL       PRIMARY KEY,
    account_number  VARCHAR(32)     NOT NULL UNIQUE,
    holder_name     VARCHAR(120)    NOT NULL,
    email           VARCHAR(150)    NOT NULL,
    account_type    VARCHAR(20)     NOT NULL CHECK (account_type IN ('SAVINGS', 'CHECKING')),
    status          VARCHAR(20)     NOT NULL CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    balance         NUMERIC(19, 4)  NOT NULL DEFAULT 0.0000 CHECK (balance >= 0),
    currency        VARCHAR(3)      NOT NULL DEFAULT 'INR',
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_accounts_status ON accounts(status);
CREATE INDEX IF NOT EXISTS idx_accounts_type ON accounts(account_type);
CREATE INDEX IF NOT EXISTS idx_accounts_holder_name ON accounts(holder_name);
--rollback DROP TABLE IF EXISTS accounts;

--changeset neo:001-create-ledger-entries-table
CREATE TABLE IF NOT EXISTS ledger_entries (
    id              BIGSERIAL       PRIMARY KEY,
    account_id      BIGINT          NOT NULL REFERENCES accounts(id),
    entry_type      VARCHAR(10)     NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount          NUMERIC(19, 4)  NOT NULL CHECK (amount > 0),
    balance_after   NUMERIC(19, 4)  NOT NULL CHECK (balance_after >= 0),
    description     VARCHAR(255)    NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ledger_account_created ON ledger_entries(account_id, created_at DESC);
--rollback DROP TABLE IF EXISTS ledger_entries;
