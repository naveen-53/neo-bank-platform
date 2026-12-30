--liquibase formatted sql

--changeset neo:001-create-transactions-table
CREATE TABLE IF NOT EXISTS transactions.transactions (
    id                      BIGSERIAL       PRIMARY KEY,
    account_id              BIGINT          NOT NULL,
    transaction_type        VARCHAR(10)     NOT NULL CHECK (transaction_type IN ('DEBIT', 'CREDIT')),
    amount                  NUMERIC(19, 4)  NOT NULL CHECK (amount > 0),
    currency                VARCHAR(3)      NOT NULL DEFAULT 'INR',
    balance_before          NUMERIC(19, 4)  NOT NULL DEFAULT 0.0000,
    balance_after           NUMERIC(19, 4)  NOT NULL DEFAULT 0.0000,
    reference_number        VARCHAR(64)     NOT NULL UNIQUE,
    description             VARCHAR(255)    NOT NULL,
    status                  VARCHAR(20)     NOT NULL CHECK (status IN ('COMPLETED', 'REVERSED', 'FAILED')),
    failure_reason          VARCHAR(255),
    original_transaction_id BIGINT          REFERENCES transactions.transactions(id),
    reversed_by_id          BIGINT          REFERENCES transactions.transactions(id),
    reversed_at             TIMESTAMPTZ,
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tx_account_created ON transactions.transactions(account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_tx_type_status ON transactions.transactions(transaction_type, status);
CREATE INDEX IF NOT EXISTS idx_tx_reference ON transactions.transactions(reference_number);
--rollback DROP TABLE IF EXISTS transactions.transactions;
