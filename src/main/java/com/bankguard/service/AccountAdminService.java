
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURE ACCOUNT ADMINISTRATION
// PART 18 - SESSION REVOCATION
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use BankGuard's local SQLite database.
import com.bankguard.database.DatabaseManager;

// I use my authentication and access-control services.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SecurityRole;
import com.bankguard.security.PasswordHasher;

// I record account changes and revoke old sessions.
import com.bankguard.security.SecurityAuditRepository;
import com.bankguard.security.AccountSessionVersionRepository;

import com.bankguard.security.SecurityAuditRepository.EventType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class AccountAdminService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final AuthorizationService authorization;

    private final SecurityAuditRepository auditRepository;

    private final AccountSessionVersionRepository
            sessionVersionRepository;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AccountAdminService(SessionManager sessions) {

        // ========== VALIDATION ==========

        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        authorization = new AuthorizationService(sessions);

        auditRepository = new SecurityAuditRepository();

        sessionVersionRepository =
                new AccountSessionVersionRepository();
    }

    // ========================================================
    // 3. CHECKING ADMINISTRATOR PERMISSION
    // ========================================================

    private SessionManager.Identity requireAdmin() {

        // I obtain the actual administrator identity
        // from the authenticated BankGuard session.
        return authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );
    }

    // ========================================================
    // 4. REGISTERING EMPLOYEE LOGIN ACCOUNTS
    // ========================================================

    public String registerAccount(
            int employeeId,
            String username,
            char[] password) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity administrator;

        String validUsername;
        String passwordHash;

        int rowsInserted;
        int accountId;

        // ========== VALIDATION ==========

        administrator = requireAdmin();

        if (employeeId <= 0
                || username == null
                || password == null) {

            return "Invalid account registration details.";
        }

        validUsername = username.trim();

        if (!validUsername.matches(
                "[A-Za-z][A-Za-z0-9._-]{2,49}"
        )) {

            return "Invalid username.";
        }

        if (password.length < 12
                || password.length > 1024) {

            return "Password must contain between "
                    + "12 and 1024 characters.";
        }

        // ========== INITIALISATION ==========

        passwordHash = PasswordHasher.hashPassword(password);

        rowsInserted = 0;
        accountId = 0;

        // ========== DATABASE PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            conn.setAutoCommit(false);

            try {

                // I register an account only for
                // an employee who already exists.
                String sql = """
                        INSERT INTO auth_accounts (
                            employee_id,
                            username,
                            password_hash
                        )
                        SELECT user_id, ?, ?
                        FROM users
                        WHERE user_id = ?
                        """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(sql)) {

                    stmt.setString(1, validUsername);
                    stmt.setString(2, passwordHash);
                    stmt.setInt(3, employeeId);

                    rowsInserted = stmt.executeUpdate();
                }

                if (rowsInserted != 1) {

                    conn.rollback();

                    return "Employee not found.";
                }

                // I retrieve the account ID created
                // through this SQLite connection.
                try (Statement stmt = conn.createStatement();

                     ResultSet results =
                             stmt.executeQuery(
                                     "SELECT last_insert_rowid()"
                             )) {

                    if (!results.next()) {

                        throw new SQLException(
                                "New account ID was not found."
                        );
                    }

                    accountId = results.getInt(1);
                }

                // I record the account creation
                // without including the password.
                auditRepository.recordEvent(
                        conn,
                        EventType.ACCOUNT_CREATED,
                        administrator.accountId(),
                        accountId,
                        "Employee login account registered"
                );

                conn.commit();

                return "Authentication account "
                        + "registered successfully!";

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            return "Account registration failed.";
        }
    }

    // ========================================================
    // 5. ASSIGNING AN EMPLOYEE SECURITY ROLE
    // ========================================================

    public String assignRole(
            int accountId,
            SecurityRole role) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity administrator;

        String sql;
        int rowsInserted;

        // ========== VALIDATION ==========

        administrator = requireAdmin();

        if (accountId <= 0 || role == null) {

            return "Invalid account or role.";
        }

        // I do not allow an administrator
        // to assign ADMIN to their own account.
        if (accountId == administrator.accountId()
                && role == SecurityRole.ADMIN) {

            return "Self-assignment of ADMIN is not allowed.";
        }

        // ========== INITIALISATION ==========

        sql = """
                INSERT OR IGNORE INTO auth_account_roles (
                    account_id,
                    role_id
                )
                SELECT a.account_id, r.role_id
                FROM auth_accounts a
                CROSS JOIN auth_roles r
                WHERE a.account_id = ?
                  AND a.account_status = 'Active'
                  AND r.role_name = ?
                """;

        rowsInserted = 0;

        // ========== DATABASE PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            conn.setAutoCommit(false);

            try {

                // I assign a role only to an
                // existing active employee account.
                try (PreparedStatement stmt =
                             conn.prepareStatement(sql)) {

                    stmt.setInt(1, accountId);

                    stmt.setString(2, role.name());

                    rowsInserted = stmt.executeUpdate();
                }

                if (rowsInserted != 1) {

                    conn.rollback();

                    return "Role was not assigned. "
                            + "The account may be inactive "
                            + "or already have this role.";
                }

                // I invalidate older sessions because
                // the account's permissions have changed.
                sessionVersionRepository.revokeSessions(
                        conn,
                        accountId
                );

                // I record who assigned the role.
                auditRepository.recordEvent(
                        conn,
                        EventType.ROLE_ASSIGNED,
                        administrator.accountId(),
                        accountId,
                        "Assigned role: " + role.name()
                );

                conn.commit();

                return "Security role assigned successfully. "
                        + "Existing sessions were revoked.";

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            return "Unable to assign security role.";
        }
    }

    // ========================================================
    // 6. DISABLING ACCOUNTS SAFELY
    // ========================================================

    public String disableAccount(int accountId) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity administrator;

        String sql;
        int rowsUpdated;

        // ========== VALIDATION ==========

        administrator = requireAdmin();

        if (accountId <= 0) {

            return "Invalid account ID.";
        }

        // I prevent an administrator from disabling
        // their own currently authenticated account.
        if (accountId == administrator.accountId()) {

            return "You cannot disable your own account.";
        }

        // ========== INITIALISATION ==========

        // I prevent the last active administrator
        // from being disabled.
        sql = """
                UPDATE auth_accounts AS target
                SET account_status = 'Disabled'
                WHERE target.account_id = ?
                  AND target.account_status != 'Disabled'
                  AND (
                      NOT EXISTS (
                          SELECT 1
                          FROM auth_account_roles ar
                          JOIN auth_roles r
                              ON r.role_id = ar.role_id
                          WHERE ar.account_id = target.account_id
                            AND r.role_name = 'ADMIN'
                      )
                      OR (
                          SELECT COUNT(DISTINCT a.account_id)
                          FROM auth_accounts a
                          JOIN auth_account_roles ar
                              ON ar.account_id = a.account_id
                          JOIN auth_roles r
                              ON r.role_id = ar.role_id
                          WHERE a.account_status = 'Active'
                            AND r.role_name = 'ADMIN'
                      ) > 1
                  )
                """;

        rowsUpdated = 0;

        // ========== DATABASE PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            conn.setAutoCommit(false);

            try {

                // I disable the selected account only
                // when the database rules allow it.
                try (PreparedStatement stmt =
                             conn.prepareStatement(sql)) {

                    stmt.setInt(1, accountId);

                    rowsUpdated = stmt.executeUpdate();
                }

                if (rowsUpdated != 1) {

                    conn.rollback();

                    return "Account was not disabled. "
                            + "It may be unavailable or protected "
                            + "as the last active administrator.";
                }

                // I revoke every session associated
                // with the disabled account.
                sessionVersionRepository.revokeSessions(
                        conn,
                        accountId
                );

                // I save the administrator's action
                // in the security audit log.
                auditRepository.recordEvent(
                        conn,
                        EventType.ACCOUNT_DISABLED,
                        administrator.accountId(),
                        accountId,
                        "Authentication account disabled"
                );

                conn.commit();

                return "Account disabled successfully. "
                        + "Previous sessions are invalid.";

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            return "Unable to disable account.";
        }
    }

    // ========================================================
    // 7. UNLOCKING A LOCKED EMPLOYEE ACCOUNT
    // ========================================================

    public String unlockAccount(int accountId) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity administrator;

        String sql;
        int rowsUpdated;

        // ========== VALIDATION ==========

        administrator = requireAdmin();

        if (accountId <= 0) {

            return "Invalid account ID.";
        }

        // ========== INITIALISATION ==========

        sql = """
                UPDATE auth_accounts
                SET account_status = 'Active',
                    failed_login_attempts = 0
                WHERE account_id = ?
                  AND account_status = 'Locked'
                """;

        rowsUpdated = 0;

        // ========== DATABASE PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            conn.setAutoCommit(false);

            try {

                // I only unlock accounts that were
                // locked after failed login attempts.
                try (PreparedStatement stmt =
                             conn.prepareStatement(sql)) {

                    stmt.setInt(1, accountId);

                    rowsUpdated = stmt.executeUpdate();
                }

                if (rowsUpdated != 1) {

                    conn.rollback();

                    return "Account was not unlocked.";
                }

                // I require a new login after unlocking.
                sessionVersionRepository.revokeSessions(
                        conn,
                        accountId
                );

                // I record the unlock decision.
                auditRepository.recordEvent(
                        conn,
                        EventType.ACCOUNT_UNLOCKED,
                        administrator.accountId(),
                        accountId,
                        "Locked authentication account unlocked"
                );

                conn.commit();

                return "Account unlocked successfully. "
                        + "A new login is required.";

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            return "Unable to unlock account.";
        }
    }

    // ========================================================
    // 8. RESETTING AN EMPLOYEE PASSWORD
    // ========================================================

    public String resetPassword(
            int targetAccountId,
            char[] newPassword) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity administrator;

        String sql;
        String passwordHash;

        int rowsUpdated;

        // ========== VALIDATION ==========

        administrator = requireAdmin();

        if (targetAccountId <= 0
                || newPassword == null) {

            return "Invalid password reset details.";
        }

        // I require another authorised administrator
        // to reset this administrator's password.
        if (targetAccountId == administrator.accountId()) {

            return "Self-service password reset is not allowed.";
        }

        if (newPassword.length < 12
                || newPassword.length > 1024) {

            return "Password must contain between "
                    + "12 and 1024 characters.";
        }

        // ========== INITIALISATION ==========

        // I hash the replacement password.
        passwordHash = PasswordHasher.hashPassword(
                newPassword
        );

        sql = """
                UPDATE auth_accounts
                SET password_hash = ?,
                    failed_login_attempts = 0,
                    account_status = 'Active'
                WHERE account_id = ?
                  AND account_status IN ('Active', 'Locked')
                """;

        rowsUpdated = 0;

        // ========== DATABASE PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            conn.setAutoCommit(false);

            try {

                // I replace the stored password hash.
                // I do not reactivate disabled accounts.
                try (PreparedStatement stmt =
                             conn.prepareStatement(sql)) {

                    stmt.setString(1, passwordHash);
                    stmt.setInt(2, targetAccountId);

                    rowsUpdated = stmt.executeUpdate();
                }

                if (rowsUpdated != 1) {

                    conn.rollback();

                    return "Password was not reset. "
                            + "Check the account status.";
                }

                // I revoke all previously issued
                // login sessions for this account.
                sessionVersionRepository.revokeSessions(
                        conn,
                        targetAccountId
                );

                // I record the password reset,
                // never the password or its hash.
                auditRepository.recordEvent(
                        conn,
                        EventType.PASSWORD_RESET,
                        administrator.accountId(),
                        targetAccountId,
                        "Administrator reset account password"
                );

                // I save all changes together.
                conn.commit();

                return "Password reset successfully. "
                        + "Previous sessions are invalid.";

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            return "Password reset failed.";
        }
    }

    // ========================================================
    // 9. ROLLING BACK FAILED TRANSACTIONS
    // ========================================================

    private void rollback(
            Connection conn,
            Exception originalError) {

        // ========== PROCESSING ==========

        // I reverse partial updates when any
        // administrator operation fails.
        try {

            conn.rollback();

        } catch (SQLException rollbackError) {

            originalError.addSuppressed(rollbackError);
        }
    }
}
