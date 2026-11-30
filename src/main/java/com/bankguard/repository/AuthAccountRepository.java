
package com.bankguard.repository;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATION ACCOUNT REPOSITORY
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing database connection and SQL loader.
import com.bankguard.database.DatabaseManager;
import com.bankguard.database.SqlLoader;

// I use JDBC to safely store authentication accounts.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// I handle errors when reading SQL resources.
import java.io.IOException;

public class AuthAccountRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I store my account registration SQL separately.
    private static final String CREATE_ACCOUNT_FILE =
            "/sql/auth/create_account.sql";

    // ========================================================
    // 2. CHECKING WHETHER AN EMPLOYEE EXISTS
    // ========================================================

    public boolean employeeExists(int employeeId)
            throws SQLException {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT 1 FROM users WHERE user_id = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);

            try (ResultSet results = stmt.executeQuery()) {

                // ========== OUTPUT ==========

                return results.next();
            }
        }
    }

    // ========================================================
    // 3. CHECKING WHETHER AN EMPLOYEE HAS AN ACCOUNT
    // ========================================================

    public boolean accountExistsForEmployee(int employeeId)
            throws SQLException {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT 1 FROM auth_accounts "
                + "WHERE employee_id = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);

            try (ResultSet results = stmt.executeQuery()) {

                // ========== OUTPUT ==========

                return results.next();
            }
        }
    }

    // ========================================================
    // 4. CHECKING WHETHER A USERNAME EXISTS
    // ========================================================

    public boolean usernameExists(String username)
            throws SQLException {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT 1 FROM auth_accounts "
                + "WHERE username = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setString(1, username);

            try (ResultSet results = stmt.executeQuery()) {

                // ========== OUTPUT ==========

                return results.next();
            }
        }
    }

    // ========================================================
    // 5. SAVING A NEW AUTHENTICATION ACCOUNT
    // ========================================================

    public int saveAccount(
            int employeeId,
            String username,
            String passwordHash)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        String sql;

        int rowsInserted;

        // ========== VALIDATION ==========

        // I reject invalid information before saving.
        if (employeeId <= 0
                || username == null
                || username.isBlank()
                || passwordHash == null
                || passwordHash.isBlank()) {

            throw new IllegalArgumentException(
                    "Valid account information is required."
            );
        }

        // ========== INITIALISATION ==========

        sql = SqlLoader.loadSql(CREATE_ACCOUNT_FILE);

        rowsInserted = 0;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            // I link the account to its employee.
            stmt.setInt(1, employeeId);

            // I store the requested username.
            stmt.setString(2, username);

            // I store only the derived password hash.
            stmt.setString(3, passwordHash);

            // I let SQLite enforce foreign keys and
            // uniqueness when saving the account.
            rowsInserted = stmt.executeUpdate();
        }

        // ========== OUTPUT ==========

        return rowsInserted;
    }
}
