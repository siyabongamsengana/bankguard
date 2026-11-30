
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURITY SETUP AND DATABASE MIGRATIONS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I reuse my local SQLite database connection.
import com.bankguard.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class SecuritySetup {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I define the security audit table.
    private static final String AUDIT_TABLE_SCHEMA = """
            (
                audit_id INTEGER PRIMARY KEY AUTOINCREMENT,

                event_type TEXT NOT NULL
                    CHECK (event_type IN (
                        'ACCOUNT_CREATED',
                        'ROLE_ASSIGNED',
                        'ACCOUNT_DISABLED',
                        'ACCOUNT_UNLOCKED',
                        'PASSWORD_RESET'
                    )),

                actor_account_id INTEGER NOT NULL,

                target_account_id INTEGER NOT NULL,

                event_details TEXT NOT NULL,

                created_at TEXT NOT NULL
                    DEFAULT CURRENT_TIMESTAMP,

                FOREIGN KEY (actor_account_id)
                    REFERENCES auth_accounts(account_id),

                FOREIGN KEY (target_account_id)
                    REFERENCES auth_accounts(account_id)
            )
            """;

    // I store a session version for each account.
    private static final String CREATE_SESSION_VERSIONS = """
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

    private SecuritySetup() {

        // I prevent unnecessary instances.
    }

    // ========================================================
    // 3. INITIALISING SECURITY
    // ========================================================

    public static void initialiseRoles()
            throws SQLException {

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            // I use one transaction for security setup.
            conn.setAutoCommit(false);

            try {

                // I create or upgrade the audit table.
                createAuditTableIfMissing(conn);

                upgradeAuditTableIfRequired(conn);

                createAuditIndexes(conn);

                // I create the session revocation table.
                createSessionVersionTable(conn);

                // I make the supported roles available.
                registerRoles(conn);

                // I save the changes together.
                conn.commit();

            } catch (SQLException | RuntimeException e) {

                try {

                    conn.rollback();

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);
                }

                throw e;
            }
        }
    }

    // ========================================================
    // 4. CREATING THE AUDIT TABLE
    // ========================================================

    private static void createAuditTableIfMissing(
            Connection conn) throws SQLException {

        // ========== PROCESSING ==========

        try (Statement stmt = conn.createStatement()) {

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS "
                    + "security_audit_logs "
                    + AUDIT_TABLE_SCHEMA
            );
        }
    }

    // ========================================================
    // 5. CHECKING AUDIT TABLE COMPATIBILITY
    // ========================================================

    private static boolean supportsPasswordReset(
            Connection conn) throws SQLException {

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement("""
                             SELECT sql
                             FROM sqlite_master
                             WHERE type = 'table'
                               AND name = 'security_audit_logs'
                             """);

             ResultSet results = stmt.executeQuery()) {

            if (!results.next()) {

                return false;
            }

            String definition = results.getString("sql");

            // ========== OUTPUT ==========

            return definition != null
                    && definition.contains(
                            "'PASSWORD_RESET'"
                    );
        }
    }

    // ========================================================
    // 6. UPGRADING THE SECURITY AUDIT TABLE
    // ========================================================

    private static void upgradeAuditTableIfRequired(
            Connection conn) throws SQLException {

        // ========== VALIDATION ==========

        if (supportsPasswordReset(conn)) {

            return;
        }

        // ========== PROCESSING ==========

        // SQLite cannot directly replace an existing
        // CHECK constraint.
        //
        // I build the new table and preserve older
        // audit entries in the same transaction.
        try (Statement stmt = conn.createStatement()) {

            stmt.execute(
                    "CREATE TABLE security_audit_logs_v14 "
                    + AUDIT_TABLE_SCHEMA
            );

            // I copy the existing audit history.
            stmt.executeUpdate("""
                    INSERT INTO security_audit_logs_v14 (
                        audit_id,
                        event_type,
                        actor_account_id,
                        target_account_id,
                        event_details,
                        created_at
                    )
                    SELECT
                        audit_id,
                        event_type,
                        actor_account_id,
                        target_account_id,
                        event_details,
                        created_at
                    FROM security_audit_logs
                    """);

            // I replace the old table only after
            // copying its records.
            stmt.execute("""
                    DROP TABLE security_audit_logs
                    """);

            stmt.execute("""
                    ALTER TABLE security_audit_logs_v14
                    RENAME TO security_audit_logs
                    """);
        }
    }

    // ========================================================
    // 7. CREATING SECURITY AUDIT INDEXES
    // ========================================================

    private static void createAuditIndexes(
            Connection conn) throws SQLException {

        // ========== PROCESSING ==========

        try (Statement stmt = conn.createStatement()) {

            stmt.execute("""
                    CREATE INDEX IF NOT EXISTS
                    idx_security_audit_actor
                    ON security_audit_logs(actor_account_id)
                    """);

            stmt.execute("""
                    CREATE INDEX IF NOT EXISTS
                    idx_security_audit_target
                    ON security_audit_logs(target_account_id)
                    """);
        }
    }

    // ========================================================
    // 8. CREATING THE SESSION REVOCATION TABLE
    // ========================================================

    private static void createSessionVersionTable(
            Connection conn) throws SQLException {

        // ========== PROCESSING ==========

        // I create this table during startup,
        // before employees can sign in.
        try (Statement stmt = conn.createStatement()) {

            stmt.execute(CREATE_SESSION_VERSIONS);
        }
    }

    // ========================================================
    // 9. REGISTERING SECURITY ROLES
    // ========================================================

    private static void registerRoles(
            Connection conn) throws SQLException {

        // ========== INITIALISATION ==========

        String sql = """
                INSERT OR IGNORE INTO auth_roles (role_name)
                VALUES (?)
                """;

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            for (SecurityRole role :
                    SecurityRole.values()) {

                stmt.setString(1, role.name());

                stmt.executeUpdate();
            }
        }
    }
}
