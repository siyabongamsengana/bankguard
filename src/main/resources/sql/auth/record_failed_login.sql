
-- ============================================================
-- BANKGUARD v1.4 - RECORD FAILED LOGIN
-- ============================================================

-- I increase the failed-login count by one.
-- I lock the account when it reaches five failures.
-- I only update accounts that are currently Active.

UPDATE auth_accounts

SET
    failed_login_attempts = failed_login_attempts + 1,

    account_status = CASE

        WHEN failed_login_attempts + 1 >= 5
            THEN 'Locked'

        ELSE account_status

    END

WHERE account_id = ?
AND account_status = 'Active';
