
-- ============================================================
-- BANKGUARD v1.4 - AUTHENTICATION DATABASE MIGRATION
-- ============================================================

-- ============================================================
-- 1. AUTHENTICATION ACCOUNTS
-- ============================================================

-- I keep login accounts separate from employee records.
-- I link each account to an existing registered employee.
-- I never store plain-text passwords.

CREATE TABLE IF NOT EXISTS auth_accounts (

    account_id INTEGER PRIMARY KEY AUTOINCREMENT,

    employee_id INTEGER NOT NULL UNIQUE,

    username TEXT NOT NULL COLLATE NOCASE UNIQUE
        CHECK (
            length(trim(username)) BETWEEN 3 AND 50
        ),

    password_hash TEXT NOT NULL
        CHECK (length(password_hash) > 0),

    account_status TEXT NOT NULL DEFAULT 'Active'
        CHECK (
            account_status IN (
                'Active',
                'Disabled',
                'Locked'
            )
        ),

    failed_login_attempts INTEGER NOT NULL DEFAULT 0
        CHECK (failed_login_attempts >= 0),

    created_at TEXT NOT NULL DEFAULT
        (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),

    FOREIGN KEY (employee_id)
        REFERENCES users(user_id)
        ON DELETE RESTRICT
);

-- ============================================================
-- 2. SECURITY ROLES
-- ============================================================

-- I store application security roles independently
-- from the employee's normal job title.

CREATE TABLE IF NOT EXISTS auth_roles (

    role_id INTEGER PRIMARY KEY AUTOINCREMENT,

    role_name TEXT NOT NULL UNIQUE
        CHECK (length(trim(role_name)) > 0)
);

-- ============================================================
-- 3. ACCOUNT AND ROLE RELATIONSHIPS
-- ============================================================

-- I use this table to connect accounts to roles.
-- One account may have multiple approved roles.
-- One role may be assigned to multiple accounts.

CREATE TABLE IF NOT EXISTS auth_account_roles (

    account_id INTEGER NOT NULL,

    role_id INTEGER NOT NULL,

    PRIMARY KEY (account_id, role_id),

    FOREIGN KEY (account_id)
        REFERENCES auth_accounts(account_id)
        ON DELETE CASCADE,

    FOREIGN KEY (role_id)
        REFERENCES auth_roles(role_id)
        ON DELETE RESTRICT
);
