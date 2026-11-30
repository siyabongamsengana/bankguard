
-- ============================================================
-- BANKGUARD v1.4 - EMPLOYEE ACCOUNT REGISTRATION
-- ============================================================

-- I create a login account for a registered employee.
-- I save a password hash rather than the actual password.
-- I do not assign security roles automatically.

INSERT INTO auth_accounts (
    employee_id,
    username,
    password_hash
)
VALUES (?, ?, ?);
