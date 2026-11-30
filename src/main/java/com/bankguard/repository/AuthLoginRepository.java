
package com.bankguard.repository;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATION LOGIN REPOSITORY
// FAILED-LOGIN TRACKING AND ACCOUNT LOCKOUT
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing database connection and SQL loader.
import com.bankguard.database.DatabaseManager;
import com.bankguard.database.SqlLoader;

// I use JDBC to retrieve and update authentication records.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// I handle errors when reading SQL resources.
import java.io.IOException;

public class AuthLoginRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I keep my existing login lookup SQL query.
    private static final String FIND_LOGIN_ACCOUNT_FILE =
            "/sql/auth/find_login_account.sql";

    // I use this SQL file to record incorrect passwords.
    private static final String FAILED_LOGIN_FILE =
            "/sql/auth/record_failed_login.sql";

    // I use this SQL file after successful authentication.
    private static final String RESET_FAILED_LOGINS_FILE =
            "/sql/auth/reset_failed_logins.sql";

    // ========================================================
    // 2. REPRESENTING AN AUTHENTICATION ACCOUNT
    // ========================================================

    // I keep the database information required for login.
    // This record is not an authenticated session.

    public record LoginRecord(
            int accountId,
            int employeeId,
            String username,
            String passwordHash,
            String accountStatus
    ) {
    }

    // ========================================================
    // 3. FINDING AN ACCOUNT BY USERNAME
    // ========================================================

    public LoginRecord findByUsername(String username)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        String sql;
        LoginRecord account;

        // ========== INITIALISATION ==========

        sql = SqlLoader.loadSql(FIND_LOGIN_ACCOUNT_FILE);
        account = null;

        // ========== VALIDATION ==========

        // I reject missing usernames before searching.
        if (username == null || username.isBlank()) {

            return null;
        }

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            // I safely provide the username.
            stmt.setString(1, username.trim());

            try (ResultSet results = stmt.executeQuery()) {

                if (results.next()) {

                    // I retrieve the saved account information.
                    account = new LoginRecord(
                            results.getInt("account_id"),
                            results.getInt("employee_id"),
                            results.getString("username"),
                            results.getString("password_hash"),
                            results.getString("account_status")
                    );
                }
            }
        }

        // ========== OUTPUT ==========

        return account;
    }

    // ========================================================
    // 4. RECORDING A FAILED LOGIN
    // ========================================================

    public int recordFailedLogin(int accountId)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        String sql;
        int rowsUpdated;

        // ========== VALIDATION ==========

        // I reject invalid account identifiers.
        if (accountId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid authentication account ID."
            );
        }

        // ========== INITIALISATION ==========

        sql = SqlLoader.loadSql(FAILED_LOGIN_FILE);
        rowsUpdated = 0;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            // I identify the account being updated.
            stmt.setInt(1, accountId);

            // I record the failure and apply the lockout
            // rule in one SQLite statement.
            rowsUpdated = stmt.executeUpdate();
        }

        // ========== OUTPUT ==========

        return rowsUpdated;
    }

    // ========================================================
    // 5. RESETTING FAILED ATTEMPTS AFTER SUCCESS
    // ========================================================

    public int resetFailedLogins(int accountId)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        String sql;
        int rowsUpdated;

        // ========== VALIDATION ==========

        if (accountId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid authentication account ID."
            );
        }

        // ========== INITIALISATION ==========

        sql = SqlLoader.loadSql(RESET_FAILED_LOGINS_FILE);
        rowsUpdated = 0;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            // I update only the account that authenticated.
            stmt.setInt(1, accountId);

            // I reset the counter only if the account
            // is still marked as Active.
            rowsUpdated = stmt.executeUpdate();
        }

        // ========== OUTPUT ==========

        return rowsUpdated;
    }
}
