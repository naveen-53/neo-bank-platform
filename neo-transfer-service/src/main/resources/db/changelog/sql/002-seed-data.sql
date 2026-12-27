--liquibase formatted sql

--changeset neo:002-seed-transfers
INSERT INTO transfers (from_account_id, to_account_id, amount, currency, description, status, failure_reason)
VALUES
    (1, 2, 1000.0000, 'INR', 'Seed sample transfer - rent share',     'COMPLETED', NULL),
    (2, 3,  500.0000, 'INR', 'Seed sample transfer - dinner split',   'COMPLETED', NULL),
    (3, 4,  250.0000, 'INR', 'Seed sample transfer - frozen target',  'FAILED',    'Destination account is FROZEN');
--rollback DELETE FROM transfers WHERE description LIKE 'Seed sample transfer%';
