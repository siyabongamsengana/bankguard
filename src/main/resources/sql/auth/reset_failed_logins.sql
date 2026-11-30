
-- ============================================================
-- BANKGUARD v1.4 - RESET FAILED LOGIN COUNT
-- ============================================================

-- I reset the failed-login counter after the employee
-- successfully verifies their password.
-- I only reset accounts that are still Active.

UPDATE auth_accounts

SET failed_login_attempts = 0

WHERE account_id = ?
AND account_status = 'Active';
