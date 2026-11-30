package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATION AND REVOCATION REGRESSIONS
// ============================================================

import junit.framework.TestCase;
import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SessionManager;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SecurityRole;
import com.bankguard.service.AccountAdminService;
import com.bankguard.service.RiskService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class V14SecurityRegressionTest extends TestCase {
    private Path testDatabase;
    private String previousUrl;
    private SessionManager adminSession;
    private SessionManager analystSession;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        previousUrl = System.getProperty("bankguard.db.url");
        testDatabase = Files.createTempFile("bankguard-v14-security-", ".db");
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + testDatabase.toAbsolutePath());
        assertTrue("Security test database setup failed", new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO users (user_id, name, role) VALUES (?, ?, ?)")) {
            for (int id : new int[] {101, 102}) {
                stmt.setInt(1, id);
                stmt.setString(2, "Test Employee " + id);
                stmt.setString(3, "BankGuard Test");
                stmt.executeUpdate();
            }
        }

        adminSession = new SessionManager();
        analystSession = new SessionManager();
        assertTrue(AuthenticatedLegacyTestServices.authenticate(adminSession, 101, SecurityRole.ADMIN));
        assertTrue(AuthenticatedLegacyTestServices.authenticate(analystSession, 102, SecurityRole.RISK_ANALYST));
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            if (adminSession != null) adminSession.logout();
            if (analystSession != null) analystSession.logout();
            if (previousUrl == null) System.clearProperty("bankguard.db.url");
            else System.setProperty("bankguard.db.url", previousUrl);
            Files.deleteIfExists(testDatabase);
            Files.deleteIfExists(Path.of(testDatabase.toString() + "-wal"));
            Files.deleteIfExists(Path.of(testDatabase.toString() + "-shm"));
        } finally {
            super.tearDown();
        }
    }

    private int accountId(int employeeId) throws Exception {
        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT account_id FROM auth_accounts WHERE employee_id = ?")) {
            stmt.setInt(1, employeeId);
            try (ResultSet result = stmt.executeQuery()) {
                assertTrue(result.next());
                return result.getInt(1);
            }
        }
    }

    public void testPasswordResetRevokesExistingSession() throws Exception {
        int analystAccount = accountId(102);
        assertTrue(analystSession.isAuthenticated());
        char[] replacement = "New-BankGuard-Test-Password!".toCharArray();
        assertTrue(new AccountAdminService(adminSession)
                .resetPassword(analystAccount, replacement)
                .contains("Password reset successfully"));
        assertFalse("Old session must be revoked", analystSession.isAuthenticated());
        assertTrue("New password should work", analystSession.login("grc-test-102", replacement));
        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT COUNT(*) FROM security_audit_logs WHERE target_account_id = ? AND event_type = 'PASSWORD_RESET'")) {
            stmt.setInt(1, analystAccount);
            try (ResultSet result = stmt.executeQuery()) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }
        }
    }

    public void testDisablingAccountRevokesExistingSession() throws Exception {
        assertTrue(analystSession.isAuthenticated());
        String result = new AccountAdminService(adminSession).disableAccount(accountId(102));
        assertTrue(result, result.contains("Account disabled successfully"));
        assertFalse(analystSession.isAuthenticated());
    }

    public void testAdministratorCannotDisableOwnAccount() throws Exception {
        String result = new AccountAdminService(adminSession).disableAccount(accountId(101));
        assertTrue(result.contains("cannot disable your own account"));
        assertTrue(adminSession.isAuthenticated());
    }

    public void testAdministratorCannotResetOwnPassword() throws Exception {
        String result = new AccountAdminService(adminSession)
                .resetPassword(accountId(101), "Long-Test-Password!".toCharArray());
        assertTrue(result.contains("Self-service password reset is not allowed"));
    }

    public void testAnalystCannotApproveRiskDecision() {
        try {
            new RiskService(analystSession).changeRiskStatus(101, "Closed");
            fail("Risk Analyst must not approve risk decisions");
        } catch (SecurityException expected) {
            // I expect the restricted operation to be rejected.
        }
    }

    public void testLegacyActingEmployeeIdCannotApproveRisk() {
        String result = new RiskService().changeRiskStatus(101, "Closed", 101);
        assertTrue(result.contains("authentication required"));
    }
}
