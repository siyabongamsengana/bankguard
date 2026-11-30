
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATION DATABASE TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to check my database functionality.
import junit.framework.TestCase;

// I use my real BankGuard database manager.
import com.bankguard.database.DatabaseManager;

// I use SQL to inspect and test the authentication tables.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

// I use temporary database files for safe testing.
import java.nio.file.Files;
import java.nio.file.Path;

public class AuthenticationDatabaseTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;

    private String previousDatabaseUrl;

    // ========================================================
    // 2. PREPARING MY TEST DATABASE
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // ========== INITIALISATION ==========

        // I remember the previous database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a new temporary database for each test.
        testDatabase = Files.createTempFile(
                "bankguard-auth-test-",
                ".db"
        );

        // I prevent my tests from using bankguard.db.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // ========== PROCESSING ==========

        // I create all existing and new database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(
                "BankGuard database setup failed.",
                manager.createTables()
        );
    }

    // ========================================================
    // 3. CLEANING UP AFTER MY TESTS
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the previous database setting.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete only my temporary test files.
            if (testDatabase != null) {

                Files.deleteIfExists(testDatabase);

                Files.deleteIfExists(Path.of(
                        testDatabase.toString() + "-wal"
                ));

                Files.deleteIfExists(Path.of(
                        testDatabase.toString() + "-shm"
                ));
            }

        } finally {

            super.tearDown();
        }
    }

    // ========================================================
    // 4. TESTING AUTHENTICATION TABLE CREATION
    // ========================================================

    public void testAuthenticationTablesExist()
            throws Exception {

        // ========== VALIDATION ==========

        // I confirm all three authentication tables exist.
        assertTrue(tableExists("auth_accounts"));

        assertTrue(tableExists("auth_roles"));

        assertTrue(tableExists("auth_account_roles"));
    }

    // ========================================================
    // 5. TESTING EXISTING EMPLOYEE AND RISK RECORDS
    // ========================================================

    public void testExistingBankingRecordsArePreserved()
            throws Exception {

        // ========== DECLARATIONS ==========

        DatabaseManager manager;

        // ========== INITIALISATION ==========

        manager = new DatabaseManager();

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            // I register a fictional employee.
            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) VALUES "
                    + "(901, 'Test Employee', 'Risk Analyst')"
            );

            // I register a fictional risk linked to them.
            stmt.executeUpdate(
                    "INSERT INTO risks "
                    + "(risk_id, title, description, "
                    + "likelihood, impact, owner_id) "
                    + "VALUES "
                    + "(901, 'Authentication Test Risk', "
                    + "'Simulated banking risk', 3, 5, 901)"
            );
        }

        // I run the database setup again.
        assertTrue(manager.createTables());

        // ========== VALIDATION ==========

        // I check that the employee still exists.
        assertEquals(
                1,
                countRecords(
                        "SELECT COUNT(*) FROM users "
                        + "WHERE user_id = 901"
                )
        );

        // I check that the risk still exists.
        assertEquals(
                1,
                countRecords(
                        "SELECT COUNT(*) FROM risks "
                        + "WHERE risk_id = 901 "
                        + "AND owner_id = 901"
                )
        );

        // I check that the risk score remains correct.
        assertEquals(
                15,
                countRecords(
                        "SELECT risk_score FROM risks "
                        + "WHERE risk_id = 901"
                )
        );
    }

    // ========================================================
    // 6. TESTING REPEATED DATABASE INITIALISATION
    // ========================================================

    public void testAuthenticationMigrationCanRunAgain()
            throws Exception {

        // ========== INITIALISATION ==========

        DatabaseManager manager = new DatabaseManager();

        // ========== VALIDATION ==========

        // I confirm running the migration multiple times
        // does not produce table creation errors.
        assertTrue(manager.createTables());

        assertTrue(manager.createTables());

        // I confirm the tables still exist.
        assertTrue(tableExists("auth_accounts"));
        assertTrue(tableExists("auth_roles"));
        assertTrue(tableExists("auth_account_roles"));
    }

    // ========================================================
    // 7. TESTING ACCOUNT AND EMPLOYEE RELATIONSHIPS
    // ========================================================

    public void testAccountRequiresExistingEmployee()
            throws Exception {

        // ========== DECLARATIONS ==========

        boolean rejected;

        // ========== INITIALISATION ==========

        rejected = false;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO auth_accounts "
                     + "(employee_id, username, password_hash) "
                     + "VALUES (?, ?, ?)"
             )) {

            // I try to create an account for an employee
            // who does not exist in the bank.
            stmt.setInt(1, 999999);
            stmt.setString(2, "unknownemployee");
            stmt.setString(3, "test-placeholder-not-a-password");

            try {

                stmt.executeUpdate();

            } catch (SQLException e) {

                // I expect the foreign key to reject it.
                rejected = true;
            }
        }

        // ========== VALIDATION ==========

        assertTrue(
                "An account was allowed without an employee.",
                rejected
        );
    }

    // ========================================================
    // 8. TESTING DUPLICATE USERNAME PREVENTION
    // ========================================================

    public void testDuplicateUsernamesAreRejected()
            throws Exception {

        // ========== DECLARATIONS ==========

        boolean rejected;

        // ========== INITIALISATION ==========

        rejected = false;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            // I register two fictional bank employees.
            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) VALUES "
                    + "(902, 'First Employee', 'Risk Analyst')"
            );

            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) VALUES "
                    + "(903, 'Second Employee', 'Risk Analyst')"
            );
        }

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO auth_accounts "
                     + "(employee_id, username, password_hash) "
                     + "VALUES (?, ?, ?)"
             )) {

            // I create the first account.
            stmt.setInt(1, 902);
            stmt.setString(2, "testanalyst");
            stmt.setString(3, "test-placeholder-not-a-password");

            stmt.executeUpdate();

            // I try to reuse the username for another
            // employee, changing only the letter case.
            stmt.setInt(1, 903);
            stmt.setString(2, "TESTANALYST");
            stmt.setString(3, "another-test-placeholder");

            try {

                stmt.executeUpdate();

            } catch (SQLException e) {

                // I expect the UNIQUE rule to reject it.
                rejected = true;
            }
        }

        // ========== VALIDATION ==========

        assertTrue(
                "Duplicate usernames were allowed.",
                rejected
        );
    }

    // ========================================================
    // 9. HELPER: CHECKING WHETHER A TABLE EXISTS
    // ========================================================

    private boolean tableExists(String tableName)
            throws Exception {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT name FROM sqlite_master "
                + "WHERE type = 'table' AND name = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setString(1, tableName);

            try (ResultSet results = stmt.executeQuery()) {

                // ========== OUTPUT ==========

                return results.next();
            }
        }
    }

    // ========================================================
    // 10. HELPER: READING A NUMERIC DATABASE RESULT
    // ========================================================

    private int countRecords(String sql) throws Exception {

        // I use this helper only with SQL statements
        // written directly inside this test class.

        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement();
             ResultSet results = stmt.executeQuery(sql)) {

            assertTrue(results.next());

            return results.getInt(1);
        }
    }
}
