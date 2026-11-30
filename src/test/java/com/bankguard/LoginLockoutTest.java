
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - LOGIN LOCKOUT TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to automate security control testing.
import junit.framework.TestCase;

// I use my real database and authentication services.
import com.bankguard.database.DatabaseManager;
import com.bankguard.service.AuthAccountService;
import com.bankguard.service.LoginService;

// I inspect authentication records using JDBC.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

// I use temporary SQLite databases.
import java.nio.file.Files;
import java.nio.file.Path;

// I clear temporary passwords after testing.
import java.util.Arrays;

public class LoginLockoutTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private static final int EMPLOYEE_ID = 701;

    private static final String USERNAME = "test.reviewer";

    private static final String CORRECT_PASSWORD =
            "BankGuardExample2026!";

    private static final String WRONG_PASSWORD =
            "IncorrectExample2026!";

    private Path testDatabase;

    private String previousDatabaseUrl;

    private AuthAccountService accountService;
    private LoginService loginService;

    // ========================================================
    // 2. PREPARING MY TEST DATABASE
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // ========== INITIALISATION ==========

        // I remember the previous database configuration.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a unique temporary database.
        testDatabase = Files.createTempFile(
                "bankguard-lockout-test-",
                ".db"
        );

        // I direct all test queries to the temporary file.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // ========== PROCESSING ==========

        // I initialise BankGuard's database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(manager.createTables());

        // I create a fictional reviewer.
        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) "
                    + "VALUES (701, 'Test Reviewer', "
                    + "'Independent Reviewer')"
            );
        }

        // I prepare the services being tested.
        accountService = new AuthAccountService();
        loginService = new LoginService();

        // I create an actual test account using
        // BankGuard's password hashing implementation.
        registerTestAccount();
    }

    // ========================================================
    // 3. CLEANING UP AFTER EACH TEST
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the previous database configuration.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete only my temporary database files.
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
    // 4. TESTING A SINGLE FAILED LOGIN
    // ========================================================

    public void testIncorrectPasswordIncreasesCounter()
            throws Exception {

        // ========== PROCESSING ==========

        LoginService.LoginResult result =
                attemptLogin(USERNAME, WRONG_PASSWORD);

        // ========== VALIDATION ==========

        // I reject the incorrect password.
        assertFalse(result.successful());

        // I confirm the failed attempt was recorded.
        assertEquals(1, getFailedAttempts());

        // I confirm the account remains Active.
        assertEquals("Active", getAccountStatus());
    }

    // ========================================================
    // 5. TESTING ACCOUNT LOCKOUT
    // ========================================================

    public void testFiveFailuresLockAccount()
            throws Exception {

        // ========== PROCESSING ==========

        // I submit five incorrect passwords.
        for (int attempt = 1; attempt <= 5; attempt++) {

            LoginService.LoginResult result =
                    attemptLogin(USERNAME, WRONG_PASSWORD);

            assertFalse(result.successful());
        }

        // ========== VALIDATION ==========

        // I confirm the fifth attempt locked the account.
        assertEquals(5, getFailedAttempts());

        assertEquals("Locked", getAccountStatus());
    }

    // ========================================================
    // 6. TESTING CORRECT PASSWORD AFTER LOCKOUT
    // ========================================================

    public void testLockedAccountRejectsCorrectPassword()
            throws Exception {

        // ========== PROCESSING ==========

        // I lock the account through incorrect attempts.
        for (int attempt = 1; attempt <= 5; attempt++) {

            attemptLogin(USERNAME, WRONG_PASSWORD);
        }

        // I now try the correct password.
        LoginService.LoginResult result =
                attemptLogin(USERNAME, CORRECT_PASSWORD);

        // ========== VALIDATION ==========

        // I confirm a correct password does not
        // automatically unlock the account.
        assertFalse(result.successful());

        assertEquals("Locked", getAccountStatus());

        assertEquals(5, getFailedAttempts());
    }

    // ========================================================
    // 7. TESTING SUCCESSFUL LOGIN COUNTER RESET
    // ========================================================

    public void testSuccessfulLoginResetsFailedAttempts()
            throws Exception {

        // ========== PROCESSING ==========

        // I first enter two incorrect passwords.
        attemptLogin(USERNAME, WRONG_PASSWORD);
        attemptLogin(USERNAME, WRONG_PASSWORD);

        // I confirm both failures were counted.
        assertEquals(2, getFailedAttempts());

        // I now enter the correct password.
        LoginService.LoginResult result =
                attemptLogin(USERNAME, CORRECT_PASSWORD);

        // ========== VALIDATION ==========

        assertTrue(result.successful());

        assertEquals(0, getFailedAttempts());

        assertEquals("Active", getAccountStatus());
    }

    // ========================================================
    // 8. TESTING AN UNKNOWN USERNAME
    // ========================================================

    public void testUnknownUsernameDoesNotChangeOtherAccount()
            throws Exception {

        // ========== PROCESSING ==========

        LoginService.LoginResult result =
                attemptLogin(
                        "unknown.employee",
                        WRONG_PASSWORD
                );

        // ========== VALIDATION ==========

        // I reject the unknown account.
        assertFalse(result.successful());

        // I confirm no existing account was changed.
        assertEquals(0, getFailedAttempts());

        assertEquals("Active", getAccountStatus());
    }

    // ========================================================
    // 9. HELPER: REGISTERING MY TEST ACCOUNT
    // ========================================================

    private void registerTestAccount() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = CORRECT_PASSWORD.toCharArray();

        // ========== PROCESSING ==========

        try {

            String result = accountService.registerAccount(
                    EMPLOYEE_ID,
                    USERNAME,
                    password
            );

            // ========== VALIDATION ==========

            assertEquals(
                    "Authentication account "
                    + "registered successfully!",
                    result
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 10. HELPER: ATTEMPTING A LOGIN
    // ========================================================

    private LoginService.LoginResult attemptLogin(
            String username,
            String passwordText) {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = passwordText.toCharArray();

        // ========== PROCESSING ==========

        try {

            // ========== OUTPUT ==========

            return loginService.verifyLogin(
                    username,
                    password
            );

        } finally {

            // I clear the temporary character array.
            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 11. HELPER: READING THE FAILED-LOGIN COUNTER
    // ========================================================

    private int getFailedAttempts() throws Exception {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT failed_login_attempts "
                + "FROM auth_accounts WHERE employee_id = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, EMPLOYEE_ID);

            try (ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                // ========== OUTPUT ==========

                return results.getInt(
                        "failed_login_attempts"
                );
            }
        }
    }

    // ========================================================
    // 12. HELPER: READING THE ACCOUNT STATUS
    // ========================================================

    private String getAccountStatus() throws Exception {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "SELECT account_status "
                + "FROM auth_accounts WHERE employee_id = ?";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, EMPLOYEE_ID);

            try (ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                // ========== OUTPUT ==========

                return results.getString("account_status");
            }
        }
    }
}
