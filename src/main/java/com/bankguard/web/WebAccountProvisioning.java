package com.bankguard.web;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.PasswordHasher;
import com.bankguard.security.SecurityAuditRepository;
import com.bankguard.security.SessionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;

/** Local-only account provisioning; all account creation is transactional and audited. */
public final class WebAccountProvisioning {
    private WebAccountProvisioning() {}

    public static boolean needsInitialSetup() throws SQLException {
        try (Connection c = DatabaseManager.connect()) {
            return !administratorExists(c);
        }
    }

    private static boolean administratorExists(Connection c) throws SQLException {
        String sql = "SELECT 1 FROM auth_accounts a JOIN auth_account_roles ar ON ar.account_id=a.account_id "
          + "JOIN auth_roles r ON r.role_id=ar.role_id WHERE r.role_name='ADMIN' LIMIT 1";
        try (PreparedStatement p=c.prepareStatement(sql); ResultSet rs=p.executeQuery()) {
            return rs.next();
        }
    }

    public static void firstAdministrator(String employeeName, String username, char[] password)
            throws SQLException {
        provision(null, employeeName, username, password, "ADMIN", true);
    }

    public static void createEmployee(SessionManager adminSession, String employeeName,
                                      String username, char[] password, String role)
            throws SQLException {
        if (adminSession == null) throw new SecurityException("Administrator login required.");
        if (!("RISK_ANALYST".equals(role) || "IT_OPERATIONS_MANAGER".equals(role)
                || "INDEPENDENT_REVIEWER".equals(role) || "INTERNAL_AUDITOR".equals(role)
                || "CRO".equals(role) || "ADMIN".equals(role))) {
            throw new IllegalArgumentException("Choose an available role.");
        }
        provision(adminSession, employeeName, username, password, role, false);
    }

    private static void provision(SessionManager adminSession, String name,
                                  String username, char[] password, String role,
                                  boolean firstAccount) throws SQLException {
        if (name == null || name.isBlank() || name.trim().length() > 100)
            throw new IllegalArgumentException("Enter your name (1–100 characters).");
        if (username == null || !username.trim().matches("[A-Za-z][A-Za-z0-9._-]{2,49}"))
            throw new IllegalArgumentException("Username must start with a letter and use 3–50 characters.");
        if (password == null || password.length < 12 || password.length > 1024)
            throw new IllegalArgumentException("Password must contain 12–1024 characters.");

        // Expensive hashing is performed before acquiring SQLite's write lock.
        String hash = PasswordHasher.hashPassword(password);
        try (Connection c = DatabaseManager.connect()) {
            boolean active = false;
            try {
                try (Statement s=c.createStatement()) { s.execute("BEGIN IMMEDIATE"); }
                active = true;
                int actor = -1;
                if (firstAccount) {
                    if (administratorExists(c)) throw new IllegalStateException("Initial setup is already complete.");
                } else {
                    SessionManager.Identity identity = new AuthorizationService(adminSession)
                        .requirePermission(Permission.MANAGE_ACCOUNTS);
                    actor = identity.accountId();
                }
                int employee;
                try (PreparedStatement ps=c.prepareStatement("INSERT INTO users (name, role) VALUES (?, ?)")) {
                    ps.setString(1,name.trim());
                    ps.setString(2,role);
                    if(ps.executeUpdate()!=1) throw new SQLException("Employee could not be created.");
                }
                employee=lastId(c);
                int account;
                try (PreparedStatement ps=c.prepareStatement("INSERT INTO auth_accounts (employee_id,username,password_hash) VALUES (?,?,?)")) {
                    ps.setInt(1,employee); ps.setString(2,username.trim()); ps.setString(3,hash);
                    if(ps.executeUpdate()!=1) throw new SQLException("Account could not be created.");
                }
                account=lastId(c);
                assign(c, account, role);
                new SecurityAuditRepository().recordEvent(c, SecurityAuditRepository.EventType.ACCOUNT_CREATED,
                        firstAccount ? account : actor,account,
                        firstAccount ? "Initial browser administrator created" : "Administrator provisioned employee account");
                try (Statement s=c.createStatement()) {s.execute("COMMIT");}
                active=false;
            } catch (SQLException | RuntimeException ex) {
                if(active) try(Statement s=c.createStatement()){s.execute("ROLLBACK");}catch(SQLException ignored){}
                throw ex;
            }
        }
    }

    private static int lastId(Connection c) throws SQLException {
        try(Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT last_insert_rowid()")){
            if(!r.next()) throw new SQLException("Generated ID unavailable.");
            return r.getInt(1);
        }
    }

    private static void assign(Connection c, int account, String role) throws SQLException {
        String sql="INSERT INTO auth_account_roles (account_id,role_id) "
                 + "SELECT ?,role_id FROM auth_roles WHERE role_name=?";
        try(PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,account);p.setString(2,role);
            if(p.executeUpdate()!=1) throw new SQLException("Role assignment failed.");
        }
    }
}
