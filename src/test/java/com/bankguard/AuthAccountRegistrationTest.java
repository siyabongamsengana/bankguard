
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - ACCOUNT REGISTRATION TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to test account registration.
import junit.framework.TestCase;

// I use my BankGuard database and registration service.
import com.bankguard.database.DatabaseManager;
import com.bankguard.service.AuthAccountService;
import com.bankguard.security.PasswordHasher;

// I inspect the accounts saved in SQLite.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

// I protect my real database using temporary files.
import java.nio.file.Files;
import java.nio.file.Path;

// I clear temporary password arrays.
import java.util.Arrays;

public class AuthAccountRegistrationTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;

    private String previousDatabaseUrl;

    private AuthAccountService accountService;

    // ========================================================
    // 2. PREPARING EACH TEST
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // ========== INITIALISATION ==========

        // I remember the previous database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a separate temporary SQLite database.
        testDatabase = Files.createTempFile(
                "bankguard-account-test-",
                ".db"
        );

        // I make BankGuard use only this test database.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // ========== PROCESSING ==========

        // I create my current database schema.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(manager.createTables());

        // I register fictional employees for testing.
        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) VALUES "
                    + "(501, 'Thabo', 'Risk Analyst')"
            );

            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) VALUES "
                    + "(502, 'Lerato', 'Independent Reviewer')"
            );
        }

        // I prepare the registration service.
        accountService = new AuthAccountService();
    }

    // ========================================================
    // 3. CLEANING UP AFTER EACH TEST
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the previous database property.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete only my temporary test database.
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
    // 4. TESTING SUCCESSFUL ACCOUNT REGISTRATION
    // ========================================================

    public void testValidEmployeeCanReceiveAccount()
            throws Exception {

        // ========== DECLARATIONS ==========

        char[] password;
        String result;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            // ========== VALIDATION ==========

            assertEquals(
                    "Authentication account "
                    + "registered successfully!",
                    result
            );

            assertEquals(1, countAccounts());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 5. TESTING PASSWORD HASH STORAGE
    // ========================================================

    public void testPasswordIsStoredAsHash()
            throws Exception {

        // ========== DECLARATIONS ==========

        char[] password;
        String storedHash;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            // I retrieve the stored hash, not the password.
            try (Connection conn = DatabaseManager.connect();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT password_hash "
                         + "FROM auth_accounts "
                         + "WHERE employee_id = 501"
                 );
                 ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                storedHash = results.getString("password_hash");
            }

            // ========== VALIDATION ==========

            assertFalse(
                    storedHash.equals(
                            "ExampleSecurePassword2026!"
                    )
            );

            assertTrue(
                    storedHash.startsWith("pbkdf2_sha256$")
            );

            assertTrue(
                    PasswordHasher.verifyPassword(
                            password,
                            storedHash
                    )
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 6. TESTING NONEXISTENT EMPLOYEE REJECTION
    // ========================================================

    public void testUnknownEmployeeIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            String result = accountService.registerAccount(
                    99999,
                    "unknown.analyst",
                    password
            );

            // ========== VALIDATION ==========

            assertEquals("Employee not found.", result);

            assertEquals(0, countAccounts());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 7. TESTING DUPLICATE EMPLOYEE ACCOUNTS
    // ========================================================

    public void testEmployeeCannotRegisterTwice() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            String result = accountService.registerAccount(
                    501,
                    "thabo.second",
                    password
            );

            // ========== VALIDATION ==========

            assertEquals(
                    "Employee already has an account.",
                    result
            );

            assertEquals(1, countAccounts());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 8. TESTING DUPLICATE USERNAMES
    // ========================================================

    public void testDuplicateUsernameIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            String result = accountService.registerAccount(
                    502,
                    "THABO.ANALYST",
                    password
            );

            // ========== VALIDATION ==========

            assertEquals(
                    "Username is already registered.",
                    result
            );

            assertEquals(1, countAccounts());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 9. TESTING WEAK PASSWORD REJECTION
    // ========================================================

    public void testShortPasswordIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "short".toCharArray();

        // ========== PROCESSING ==========

        try {

            String result = accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            // ========== VALIDATION ==========

            assertTrue(
                    result.contains("12 and 1024")
            );

            assertEquals(0, countAccounts());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 10. TESTING LEAST PRIVILEGE
    // ========================================================

    public void testNewAccountHasNoAssignedRoles()
            throws Exception {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            accountService.registerAccount(
                    501,
                    "thabo.analyst",
                    password
            );

            // ========== VALIDATION ==========

            // I confirm registration does not grant
            // any security permissions automatically.
            try (Connection conn = DatabaseManager.connect();
                 Statement stmt = conn.createStatement();
                 ResultSet results = stmt.executeQuery(
                         "SELECT COUNT(*) "
                         + "FROM auth_account_roles"
                 )) {

                assertTrue(results.next());
                assertEquals(0, results.getInt(1));
            }

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 11. HELPER: COUNTING AUTHENTICATION ACCOUNTS
    // ========================================================

    private int countAccounts() {

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement();
             ResultSet results = stmt.executeQuery(
                     "SELECT COUNT(*) FROM auth_accounts"
             )) {

            assertTrue(results.next());

            // ========== OUTPUT ==========

            return results.getInt(1);

        } catch (Exception e) {

            throw new AssertionError(
                    "Could not count authentication accounts.",
                    e
            );
        }
    }
}
