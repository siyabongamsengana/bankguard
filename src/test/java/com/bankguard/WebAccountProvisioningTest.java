package com.bankguard;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SessionManager;
import com.bankguard.web.WebAccountProvisioning;
import junit.framework.TestCase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;

/** Verify that browser onboarding remains one-time, audited and local to the test database. */
public class WebAccountProvisioningTest extends TestCase {
    private Path db;
    private String original;

    @Override protected void setUp() throws Exception {
        super.setUp();
        original=System.getProperty("bankguard.db.url");
        db=Files.createTempFile("bankguard-web-onboard-", ".db");
        System.setProperty("bankguard.db.url","jdbc:sqlite:"+db.toAbsolutePath());
        assertTrue(new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();
    }

    @Override protected void tearDown() throws Exception {
        try {
            if(original==null)System.clearProperty("bankguard.db.url");
            else System.setProperty("bankguard.db.url",original);
            Files.deleteIfExists(db);
            Files.deleteIfExists(Path.of(db+"-wal"));
            Files.deleteIfExists(Path.of(db+"-shm"));
        } finally {super.tearDown();}
    }

    public void testFirstAccountCreatesEmployeeWithAdminRoleOnly() throws Exception {
        assertTrue(WebAccountProvisioning.needsInitialSetup());
        char[] password="Example-BankGuard-Password-2026!".toCharArray();
        try {WebAccountProvisioning.firstAdministrator("Demo Founder","demo-founder",password);}
        finally {Arrays.fill(password,'\0');}
        assertFalse(WebAccountProvisioning.needsInitialSetup());
        SessionManager session=new SessionManager();
        assertTrue(session.login("demo-founder","Example-BankGuard-Password-2026!".toCharArray()));
        assertTrue(new com.bankguard.security.AuthorizationService(session)
                   .hasPermission(com.bankguard.security.Permission.MANAGE_ACCOUNTS));
        assertFalse(new com.bankguard.security.AuthorizationService(session)
                   .hasPermission(com.bankguard.security.Permission.REGISTER_RISK));
        try(Connection c=DatabaseManager.connect();PreparedStatement p=c.prepareStatement(
                "SELECT COUNT(*) FROM security_audit_logs WHERE event_type='ACCOUNT_CREATED'" );
            ResultSet r=p.executeQuery()){
            assertTrue(r.next());assertEquals(1,r.getInt(1));
        }
        session.logout();
    }

    public void testCannotBootstrapTwice() throws Exception {
        char[] password="Example-BankGuard-Password-2026!".toCharArray();
        try {
            WebAccountProvisioning.firstAdministrator("First Admin","first-admin",password);
            try {
                WebAccountProvisioning.firstAdministrator("Second Admin","second-admin",password);
                fail("One-time setup must not create a second administrator");
            } catch (IllegalStateException expected) { /* setup stays closed */ }
        } finally {Arrays.fill(password,'\0');}
    }

    public void testEmployeeCreationRequiresAdminSession() throws Exception {
        try {
            WebAccountProvisioning.createEmployee(null,"Untrusted User","untrusted-user",
                "Example-BankGuard-Password-2026!".toCharArray(),"RISK_ANALYST");
            fail("An unauthenticated request must be rejected");
        } catch (SecurityException expected) { /* denied */ }
    }
}
