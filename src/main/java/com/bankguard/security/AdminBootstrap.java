
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURE FIRST ADMINISTRATOR SETUP
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing BankGuard SQLite database.
import com.bankguard.database.DatabaseManager;

// I use a real console to hide password input.
import java.io.Console;

// I use JDBC to create the first administrator.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

// I compare and clear password arrays.
import java.util.Arrays;

public final class AdminBootstrap {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String ADMIN_ROLE = "ADMIN";

    // I use my security audit repository
    // to record the first administrator setup.
    private static final SecurityAuditRepository
            auditRepository =
                    new SecurityAuditRepository();

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    private AdminBootstrap() {

        // I prevent unnecessary instances
        // of this class.
    }

    // ========================================================
    // 3. STARTING FIRST ADMINISTRATOR SETUP
    // ========================================================

    public static void run() {

        // ========== DECLARATIONS ==========

        Console console;

        String employeeInput;
        String username;

        int employeeId;

        char[] password;
        char[] confirmation;

        // ========== INITIALISATION ==========

        console = System.console();

        password = null;
        confirmation = null;

        // ========== VALIDATION ==========

        // I require a real terminal because
        // administrator passwords must remain hidden.
        if (console == null) {

            System.out.println(
                    "Administrator setup requires "
                    + "a terminal with hidden password input."
            );

            return;
        }

        // I check whether an administrator
        // has already been provisioned.
        try (Connection conn = DatabaseManager.connect()) {

            if (administratorExists(conn)) {

                System.out.println(
                        "Administrator setup is unavailable. "
                        + "An administrator already exists."
                );

                return;
            }

        } catch (SQLException e) {

            System.out.println(
                    "Unable to verify administrator setup."
            );

            return;
        }

        // ========== INPUT ==========

        System.out.println();

        System.out.println(
                "========== BANKGUARD ADMIN SETUP =========="
        );

        System.out.println(
                "This operation is only for "
                + "the initial administrator."
        );

        employeeInput = console.readLine(
                "Existing employee ID: "
        );

        // ========== VALIDATION ==========

        if (employeeInput == null) {

            System.out.println(
                    "Employee ID is required."
            );

            return;
        }

        try {

            employeeId = Integer.parseInt(
                    employeeInput.trim()
            );

        } catch (NumberFormatException e) {

            System.out.println(
                    "Invalid employee ID."
            );

            return;
        }

        if (employeeId <= 0) {

            System.out.println(
                    "Employee ID must be greater than zero."
            );

            return;
        }

        // ========== INPUT ==========

        username = console.readLine(
                "Administrator username: "
        );

        // ========== VALIDATION ==========

        if (username == null) {

            System.out.println(
                    "Username is required."
            );

            return;
        }

        username = username.trim();

        if (!username.matches(
                "[A-Za-z][A-Za-z0-9._-]{2,49}"
        )) {

            System.out.println(
                    "Invalid username. Use 3 to 50 "
                    + "characters, starting with a letter."
            );

            return;
        }

        // ========== PASSWORD INPUT ==========

        try {

            password = console.readPassword(
                    "Administrator password: "
            );

            confirmation = console.readPassword(
                    "Confirm password: "
            );

            // ========== VALIDATION ==========

            if (password == null
                    || confirmation == null) {

                System.out.println(
                        "Password input was cancelled."
                );

                return;
            }

            if (password.length < 12
                    || password.length > 1024) {

                System.out.println(
                        "Password must contain between "
                        + "12 and 1024 characters."
                );

                return;
            }

            if (!Arrays.equals(
                    password,
                    confirmation
            )) {

                System.out.println(
                        "Passwords do not match."
                );

                return;
            }

            // ========== PROCESSING ==========

            // I create the first administrator
            // using one immediate SQLite transaction.
            createFirstAdministrator(
                    employeeId,
                    username,
                    password
            );

            // ========== OUTPUT ==========

            System.out.println(
                    "First administrator created successfully."
            );

            System.out.println(
                    "You can now start BankGuard normally."
            );

        } catch (SQLException | IllegalArgumentException e) {

            // I do not expose database or password details.
            System.out.println(
                    "Administrator setup failed. "
                    + "Check the employee, username "
                    + "and existing account records."
            );

        } finally {

            // I clear both password arrays.
            if (password != null) {

                Arrays.fill(password, '\0');
            }

            if (confirmation != null) {

                Arrays.fill(confirmation, '\0');
            }
        }
    }

    // ========================================================
    // 4. CHECKING FOR AN EXISTING ADMINISTRATOR
    // ========================================================

    private static boolean administratorExists(
            Connection conn) throws SQLException {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = """
                SELECT 1
                FROM auth_accounts a
                JOIN auth_account_roles ar
                    ON ar.account_id = a.account_id
                JOIN auth_roles r
                    ON r.role_id = ar.role_id
                WHERE r.role_name = 'ADMIN'
                LIMIT 1
                """;

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql);

             ResultSet results = stmt.executeQuery()) {

            // I block setup if any administrator
            // has already been provisioned.
            return results.next();
        }
    }

    // ========================================================
    // 5. CHECKING WHETHER THE EMPLOYEE EXISTS
    // ========================================================

    private static boolean employeeExists(
            Connection conn,
            int employeeId) throws SQLException {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = """
                SELECT 1
                FROM users
                WHERE user_id = ?
                """;

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);

            try (ResultSet results =
                         stmt.executeQuery()) {

                return results.next();
            }
        }
    }

    // ========================================================
    // 6. CREATING THE FIRST ADMINISTRATOR
    // ========================================================

    private static void createFirstAdministrator(
            int employeeId,
            String username,
            char[] password) throws SQLException {

        // ========== DECLARATIONS ==========

        String passwordHash;
        String insertAccountSql;
        String assignRoleSql;

        int accountId;

        // ========== INITIALISATION ==========

        // I hash the password before storing it.
        passwordHash = PasswordHasher.hashPassword(
                password
        );

        insertAccountSql = """
                INSERT INTO auth_accounts (
                    employee_id,
                    username,
                    password_hash
                )
                VALUES (?, ?, ?)
                """;

        assignRoleSql = """
                INSERT INTO auth_account_roles (
                    account_id,
                    role_id
                )
                SELECT ?, role_id
                FROM auth_roles
                WHERE role_name = ?
                """;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect()) {

            boolean transactionStarted;

            transactionStarted = false;

            try {

                // I acquire the SQLite write lock
                // before checking for another administrator.
                //
                // This stops two bootstrap processes
                // from both passing the same check.
                try (Statement stmt = conn.createStatement()) {

                    stmt.execute("BEGIN IMMEDIATE");
                }

                transactionStarted = true;

                // ========== VALIDATION ==========

                // I repeat the administrator check
                // after acquiring the write lock.
                if (administratorExists(conn)) {

                    throw new SQLException(
                            "Administrator already exists."
                    );
                }

                // I require an existing employee record.
                if (!employeeExists(conn, employeeId)) {

                    throw new SQLException(
                            "Employee does not exist."
                    );
                }

                // ========== ACCOUNT REGISTRATION ==========

                try (PreparedStatement stmt =
                             conn.prepareStatement(
                                     insertAccountSql
                             )) {

                    stmt.setInt(1, employeeId);
                    stmt.setString(2, username);
                    stmt.setString(3, passwordHash);

                    if (stmt.executeUpdate() != 1) {

                        throw new SQLException(
                                "Account was not created."
                        );
                    }
                }

                // I retrieve the account ID from
                // the same SQLite connection.
                try (Statement stmt =
                             conn.createStatement();

                     ResultSet results =
                             stmt.executeQuery(
                                     "SELECT last_insert_rowid()"
                             )) {

                    if (!results.next()) {

                        throw new SQLException(
                                "Account ID was not generated."
                        );
                    }

                    accountId = results.getInt(1);
                }

                // ========== ROLE ASSIGNMENT ==========

                // I assign the ADMIN role to
                // the newly created account.
                try (PreparedStatement stmt =
                             conn.prepareStatement(
                                     assignRoleSql
                             )) {

                    stmt.setInt(1, accountId);
                    stmt.setString(2, ADMIN_ROLE);

                    if (stmt.executeUpdate() != 1) {

                        throw new SQLException(
                                "Administrator role was not assigned."
                        );
                    }
                }

                // ========== SECURITY AUDIT ==========

                // I record the initial administrator
                // setup in my local SQLite audit trail.
                //
                // The first administrator is both the
                // newly created account and the actor
                // associated with the bootstrap event.
                auditRepository.recordEvent(
                        conn,
                        SecurityAuditRepository.EventType
                                .ACCOUNT_CREATED,
                        accountId,
                        accountId,
                        "Initial administrator provisioned"
                );

                // ========== COMMIT ==========

                // I save the account, role and audit
                // record together.
                try (Statement stmt = conn.createStatement()) {

                    stmt.execute("COMMIT");
                }

                transactionStarted = false;

            } catch (SQLException | RuntimeException e) {

                // ========== ROLLBACK ==========

                // I reverse all changes if any
                // part of bootstrap fails.
                if (transactionStarted) {

                    try (Statement stmt =
                                 conn.createStatement()) {

                        stmt.execute("ROLLBACK");

                    } catch (SQLException rollbackError) {

                        e.addSuppressed(rollbackError);
                    }
                }

                throw e;
            }
        }
    }
}

