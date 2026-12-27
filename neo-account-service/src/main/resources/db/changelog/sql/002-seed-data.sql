--liquibase formatted sql

--changeset neo:002-seed-accounts
INSERT INTO accounts (account_number, holder_name, email, account_type, status, balance, currency)
VALUES
    ('NEO-100001', 'Aarav Sharma',  'aarav@neobank.example',  'SAVINGS',  'ACTIVE', 25000.0000, 'INR'),
    ('NEO-100002', 'Diya Patel',    'diya@neobank.example',   'CHECKING', 'ACTIVE', 15000.0000, 'INR'),
    ('NEO-100003', 'Rohan Verma',   'rohan@neobank.example',  'SAVINGS',  'ACTIVE',  5000.0000, 'INR'),
    ('NEO-100004', 'Meera Nair',    'meera@neobank.example',  'CHECKING', 'FROZEN',  2000.0000, 'INR')
ON CONFLICT (account_number) DO NOTHING;
--rollback DELETE FROM accounts WHERE account_number IN ('NEO-100001', 'NEO-100002', 'NEO-100003', 'NEO-100004');

--changeset neo:002-seed-ledger-entries
INSERT INTO ledger_entries (account_id, entry_type, amount, balance_after, description)
SELECT id, 'CREDIT', balance, balance, 'Opening seed balance'
FROM accounts
WHERE account_number IN ('NEO-100001', 'NEO-100002', 'NEO-100003', 'NEO-100004')
  AND NOT EXISTS (
      SELECT 1 FROM ledger_entries l WHERE l.account_id = accounts.id
  );
--rollback DELETE FROM ledger_entries WHERE description = 'Opening seed balance';
