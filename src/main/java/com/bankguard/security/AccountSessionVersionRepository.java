
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - ACCOUNT SESSION VERSION REPOSITORY
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use BankGuard's existing SQLite connection.
import com.bankguard.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class AccountSessionVersionRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I keep a session version for each account.
    // Increasing this number invalidates older sessions.
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS auth_session_versions (
                account_id INTEGER PRIMARY KEY,
                session_version INTEGER NOT NULL DEFAULT 0
                    CHECK (session_version >= 0),

                FOREIGN KEY (account_id)
                    REFERENCES auth_accounts(account_id)
                    ON DELETE CASCADE
            )
            """;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AccountSessionVersionRepository() {

        // I use this repository to manage
        // login-session versions.
    }

    // ========================================================
    // 3. CREATING THE SESSION VERSION TABLE
    // ========================================================

    public void initialise() throws SQLException {

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            stmt.execute(CREATE_TABLE);
        }
    }

    // ========================================================
    // 4. READING AN ACCOUNT'S SESSION VERSION
    // ========================================================

    public long getVersion(int accountId)
            throws SQLException {

        // ========== VALIDATION ==========

        if (accountId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid account ID."
            );
        }

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            return getVersion(conn, accountId);
        }
    }

    // ========================================================
    // 5. READING THE VERSION WITHIN A TRANSACTION
    // ========================================================

    public long getVersion(
            Connection conn,
            int accountId) throws SQLException {

        // ========== VALIDATION ==========

        if (conn == null || accountId <= 0) {

            throw new IllegalArgumentException(
                    "A connection and valid account ID are required."
            );
        }

        // ========== PROCESSING ==========

        String sql = """
                SELECT
                    a.account_status,
                    COALESCE(v.session_version, 0)
                        AS session_version
                FROM auth_accounts a
                LEFT JOIN auth_session_versions v
                    ON a.account_id = v.account_id
                WHERE a.account_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, accountId);

            try (ResultSet results = stmt.executeQuery()) {

                if (!results.next()) {

                    throw new SecurityException(
                            "Authentication account not found."
                    );
                }

                if (!"Active".equals(
                        results.getString("account_status"))) {

                    throw new SecurityException(
                            "Authentication account is not active."
                    );
                }

                // ========== OUTPUT ==========

                return results.getLong("session_version");
            }
        }
    }

    // ========================================================
    // 6. INVALIDATING OLDER LOGIN SESSIONS
    // ========================================================

    public void revokeSessions(
            Connection conn,
            int accountId) throws SQLException {

        // ========== VALIDATION ==========

        if (conn == null || accountId <= 0) {

            throw new IllegalArgumentException(
                    "A connection and valid account ID are required."
            );
        }

        // ========== PROCESSING ==========

        // I increase the version when an administrator
        // resets a password or revokes account access.
        //
        // I use the caller's existing database transaction
        // so this change can be committed together
        // with its security audit record.
        String sql = """
                INSERT INTO auth_session_versions (
                    account_id,
                    session_version
                )
                SELECT account_id, 1
                FROM auth_accounts
                WHERE account_id = ?
                ON CONFLICT(account_id)
                DO UPDATE SET
                    session_version = session_version + 1
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, accountId);

            if (stmt.executeUpdate() != 1) {

                throw new SQLException(
                        "Session revocation failed."
                );
            }
        }
    }

    // ========================================================
    // 7. VERIFYING A SESSION VERSION
    // ========================================================

    public boolean isVersionCurrent(
            int accountId,
            long sessionVersion) {

        // ========== VALIDATION ==========

        if (accountId <= 0 || sessionVersion < 0) {

            return false;
        }

        // ========== PROCESSING ==========

        try {

            // I compare the session's saved version
            // against the current database version.
            return getVersion(accountId) == sessionVersion;

        } catch (SQLException | SecurityException e) {

            // I deny access when the database check
            // fails or the account is not active.
            return false;
        }
    }
}
