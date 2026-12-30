--liquibase formatted sql

--changeset neo:002-seed-users
INSERT INTO accounts.users (full_name, email, phone, address, status)
VALUES
    ('Aarav Sharma', 'aarav.sharma@example.com', '+91-9876543210', 'Mumbai, MH', 'ACTIVE'),
    ('Diya Patel', 'diya.patel@example.com', '+91-9876543211', 'Ahmedabad, GJ', 'ACTIVE'),
    ('Rohan Verma', 'rohan.verma@example.com', '+91-9876543212', 'Bengaluru, KA', 'ACTIVE')
ON CONFLICT (email) DO NOTHING;
--rollback DELETE FROM accounts.users WHERE email IN ('aarav.sharma@example.com', 'diya.patel@example.com', 'rohan.verma@example.com');

--changeset neo:002-seed-accounts
INSERT INTO accounts.accounts (user_id, account_number, account_type, status, balance, currency)
SELECT u.id, v.account_number, v.account_type, v.status, v.balance, v.currency
FROM (VALUES
    ('aarav.sharma@example.com', 'NEO-100001', 'SAVINGS',  'ACTIVE', 25000.0000, 'INR'),
    ('diya.patel@example.com',   'NEO-100002', 'CHECKING', 'ACTIVE', 15000.0000, 'INR'),
    ('rohan.verma@example.com',  'NEO-100003', 'SAVINGS',  'ACTIVE',  5000.0000, 'INR'),
    ('rohan.verma@example.com',  'NEO-100004', 'CHECKING', 'FROZEN',  2000.0000, 'INR')
) AS v(email, account_number, account_type, status, balance, currency)
JOIN accounts.users u ON u.email = v.email
ON CONFLICT (account_number) DO NOTHING;
--rollback DELETE FROM accounts.accounts WHERE account_number IN ('NEO-100001', 'NEO-100002', 'NEO-100003', 'NEO-100004');
