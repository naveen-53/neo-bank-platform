--liquibase formatted sql

--changeset neo:001-create-transfers-table
CREATE TABLE IF NOT EXISTS transfers (
    id              BIGSERIAL       PRIMARY KEY,
    from_account_id BIGINT          NOT NULL,
    to_account_id   BIGINT          NOT NULL,
    amount          NUMERIC(19, 4)  NOT NULL CHECK (amount > 0),
    currency        VARCHAR(3)      NOT NULL DEFAULT 'INR',
    description     VARCHAR(255)    NOT NULL,
    status          VARCHAR(20)     NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    failure_reason  VARCHAR(255),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_transfers_status ON transfers(status);
CREATE INDEX IF NOT EXISTS idx_transfers_from_account ON transfers(from_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_transfers_to_account ON transfers(to_account_id, created_at DESC);
--rollback DROP TABLE IF EXISTS transfers;
