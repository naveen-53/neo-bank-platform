--liquibase formatted sql

--changeset neo:001-create-users-table
CREATE TABLE IF NOT EXISTS accounts.users (
    id              BIGSERIAL       PRIMARY KEY,
    full_name       VARCHAR(120)    NOT NULL,
    email           VARCHAR(150)    NOT NULL UNIQUE,
    phone           VARCHAR(20),
    address         VARCHAR(255),
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_users_status ON accounts.users(status);
CREATE INDEX IF NOT EXISTS idx_users_full_name ON accounts.users(full_name);
--rollback DROP TABLE IF EXISTS accounts.users;

--changeset neo:001-create-accounts-table
CREATE TABLE IF NOT EXISTS accounts.accounts (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES accounts.users(id),
    account_number  VARCHAR(32)     NOT NULL UNIQUE,
    account_type    VARCHAR(20)     NOT NULL CHECK (account_type IN ('SAVINGS', 'CHECKING')),
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    balance         NUMERIC(19, 4)  NOT NULL DEFAULT 0.0000 CHECK (balance >= 0),
    currency        VARCHAR(3)      NOT NULL DEFAULT 'INR',
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_accounts_user_id ON accounts.accounts(user_id);
CREATE INDEX IF NOT EXISTS idx_accounts_status ON accounts.accounts(status);
CREATE INDEX IF NOT EXISTS idx_accounts_type ON accounts.accounts(account_type);
--rollback DROP TABLE IF EXISTS accounts.accounts;
