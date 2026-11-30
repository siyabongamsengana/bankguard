
-- ============================================================
-- BANKGUARD v1.4 - FIND ACCOUNT FOR LOGIN
-- ============================================================

-- I find an authentication account by username.
-- I retrieve the saved password hash, not a password.
-- I also retrieve the account status so that
-- disabled or locked accounts cannot log in.

SELECT
    account_id,
    employee_id,
    username,
    password_hash,
    account_status
FROM auth_accounts
WHERE username = ?;
