
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - LOGIN VERIFICATION TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to automate login testing.
import junit.framework.TestCase;

// I use my real database and authentication services.
import com.bankguard.database.DatabaseManager;
import com.bankguard.service.AuthAccountService;
import com.bankguard.service.LoginService;

// I inspect and update fictional account records.
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;

// I use temporary database files.
import java.nio.file.Files;
import java.nio.file.Path;

// I clear test passwords from memory.
import java.util.Arrays;

public class LoginServiceTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;

    private String previousDatabaseUrl;

    private AuthAccountService accountService;
    private LoginService loginService;

    // ========================================================
    // 2. INITIALISING EACH TEST
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // ========== INITIALISATION ==========

        // I remember the previous database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a temporary SQLite database.
        testDatabase = Files.createTempFile(
                "bankguard-login-test-",
                ".db"
        );

        // I prevent my tests from accessing bankguard.db.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // ========== PROCESSING ==========

        // I prepare my complete BankGuard database.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(manager.createTables());

        // I register a fictional bank employee.
        try (Connection conn = DatabaseManager.connect();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                    "INSERT INTO users "
                    + "(user_id, name, role) "
                    + "VALUES (601, 'Lerato', "
                    + "'Independent Reviewer')"
            );
        }

        // I prepare the actual registration and login services.
        accountService = new AuthAccountService();
        loginService = new LoginService();
    }

    // ========================================================
    // 3. CLEANING UP AFTER EACH TEST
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
    // 4. TESTING SUCCESSFUL LOGIN VERIFICATION
    // ========================================================

    public void testCorrectPasswordIsAccepted() {

        // ========== DECLARATIONS ==========

        char[] password;
        LoginService.LoginResult result;

        // ========== INITIALISATION ==========

        registerTestAccount();

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = loginService.verifyLogin(
                    "lerato",
                    password
            );

            // ========== VALIDATION ==========

            // I confirm that the correct credentials work.
            assertTrue(result.successful());

            // I confirm BankGuard returns the correct employee.
            assertEquals(601, result.employeeId());

            assertEquals("lerato", result.username());

            assertTrue(result.accountId() > 0);

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 5. TESTING AN INCORRECT PASSWORD
    // ========================================================

    public void testIncorrectPasswordIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;
        LoginService.LoginResult result;

        // ========== INITIALISATION ==========

        registerTestAccount();

        password = "WrongPassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = loginService.verifyLogin(
                    "lerato",
                    password
            );

            // ========== VALIDATION ==========

            assertFalse(result.successful());

            assertEquals(0, result.employeeId());

            assertEquals(
                    "Invalid username or password.",
                    result.message()
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 6. TESTING UNKNOWN USERNAMES
    // ========================================================

    public void testUnknownUsernameIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;
        LoginService.LoginResult result;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = loginService.verifyLogin(
                    "unknownemployee",
                    password
            );

            // ========== VALIDATION ==========

            assertFalse(result.successful());

            assertEquals(0, result.employeeId());

            assertEquals(
                    "Invalid username or password.",
                    result.message()
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 7. TESTING DISABLED ACCOUNTS
    // ========================================================

    public void testDisabledAccountIsRejected()
            throws Exception {

        // ========== DECLARATIONS ==========

        char[] password;
        LoginService.LoginResult result;

        // ========== INITIALISATION ==========

        registerTestAccount();

        // I disable the account in my test database.
        changeAccountStatus("Disabled");

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = loginService.verifyLogin(
                    "lerato",
                    password
            );

            // ========== VALIDATION ==========

            assertFalse(result.successful());

            assertEquals(
                    "Invalid username or password.",
                    result.message()
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 8. TESTING LOCKED ACCOUNTS
    // ========================================================

    public void testLockedAccountIsRejected()
            throws Exception {

        // ========== DECLARATIONS ==========

        char[] password;
        LoginService.LoginResult result;

        // ========== INITIALISATION ==========

        registerTestAccount();

        // I simulate an already locked account.
        changeAccountStatus("Locked");

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            result = loginService.verifyLogin(
                    "lerato",
                    password
            );

            // ========== VALIDATION ==========

            assertFalse(result.successful());

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 9. TESTING MISSING LOGIN DETAILS
    // ========================================================

    public void testMissingCredentialsAreRejected() {

        // ========== VALIDATION ==========

        // I reject missing usernames and passwords.
        assertFalse(
                loginService.verifyLogin(
                        null,
                        null
                ).successful()
        );

        assertFalse(
                loginService.verifyLogin(
                        "",
                        new char[0]
                ).successful()
        );
    }

    // ========================================================
    // 10. HELPER: REGISTERING A TEST ACCOUNT
    // ========================================================

    private void registerTestAccount() {

        // ========== DECLARATIONS ==========

        char[] password;
        String result;

        // ========== INITIALISATION ==========

        password = "ExampleSecurePassword2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            // I use the real account registration service.
            result = accountService.registerAccount(
                    601,
                    "lerato",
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
    // 11. HELPER: CHANGING TEST ACCOUNT STATUS
    // ========================================================

    private void changeAccountStatus(String newStatus)
            throws Exception {

        // ========== DECLARATIONS ==========

        String sql;

        // ========== INITIALISATION ==========

        sql = "UPDATE auth_accounts "
                + "SET account_status = ? "
                + "WHERE employee_id = 601";

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setString(1, newStatus);

            // ========== VALIDATION ==========

            assertEquals(1, stmt.executeUpdate());
        }
    }
}
