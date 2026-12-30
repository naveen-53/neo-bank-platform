--liquibase formatted sql

--changeset neo:002-seed-transactions
INSERT INTO transactions.transactions (
    account_id, transaction_type, amount, currency, balance_before, balance_after,
    reference_number, description, status, failure_reason
)
VALUES
    (1, 'CREDIT', 25000.0000, 'INR',     0.0000, 25000.0000, 'TXN-SEED0001', 'Opening balance credit', 'COMPLETED', NULL),
    (2, 'CREDIT', 15000.0000, 'INR',     0.0000, 15000.0000, 'TXN-SEED0002', 'Opening balance credit', 'COMPLETED', NULL),
    (1, 'DEBIT',   1000.0000, 'INR', 25000.0000, 24000.0000, 'TXN-SEED0003', 'Utility bill payment',   'COMPLETED', NULL),
    (3, 'CREDIT',  5000.0000, 'INR',     0.0000,  5000.0000, 'TXN-SEED0004', 'Salary advance credit',  'COMPLETED', NULL),
    (4, 'DEBIT',    500.0000, 'INR',  2000.0000,  2000.0000, 'TXN-SEED0005', 'Card purchase attempt',  'FAILED', 'Account is FROZEN')
ON CONFLICT (reference_number) DO NOTHING;
--rollback DELETE FROM transactions.transactions WHERE reference_number LIKE 'TXN-SEED%';
