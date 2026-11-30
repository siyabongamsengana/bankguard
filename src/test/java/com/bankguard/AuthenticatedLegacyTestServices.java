package com.bankguard;

// Compatibility adapters for v1.3 business-rule tests. These adapters exist
// ONLY in src/test; production services still reject caller-supplied actor IDs.
// Each adapter signs into a real test account before invoking the protected
// v1.4 API, preserving the original business-rule assertions.

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.PasswordHasher;
import com.bankguard.security.SecurityRole;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SessionManager;
import com.bankguard.service.*;
import com.bankguard.model.*;

import java.sql.*;
import java.io.IOException;
import java.util.List;

@SuppressWarnings("deprecation")
public final class AuthenticatedLegacyTestServices {
    private AuthenticatedLegacyTestServices() {}

    private static final char[] TEST_PASSWORD = "BankGuard-Test-Only-2026!".toCharArray();
    private static final String TEST_HASH = PasswordHasher.hashPassword(TEST_PASSWORD);

    static boolean authenticate(SessionManager session, int employeeId,
                                        SecurityRole role) {
        if (employeeId <= 0) return false;
        try {
            SecuritySetup.initialiseRoles();
            try (Connection conn = DatabaseManager.connect()) {
                try (PreparedStatement check = conn.prepareStatement(
                        "SELECT 1 FROM users WHERE user_id = ?")) {
                    check.setInt(1, employeeId);
                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next()) return false;
                    }
                }
                try (PreparedStatement insert = conn.prepareStatement(
                        "INSERT OR IGNORE INTO auth_accounts (employee_id, username, password_hash) VALUES (?, ?, ?)")) {
                    insert.setInt(1, employeeId);
                    insert.setString(2, "grc-test-" + employeeId);
                    insert.setString(3, TEST_HASH);
                    insert.executeUpdate();
                }
                try (PreparedStatement assign = conn.prepareStatement(
                        "INSERT OR IGNORE INTO auth_account_roles (account_id, role_id) " +
                        "SELECT a.account_id, r.role_id FROM auth_accounts a CROSS JOIN auth_roles r " +
                        "WHERE a.employee_id = ? AND r.role_name = ?")) {
                    assign.setInt(1, employeeId);
                    assign.setString(2, role.name());
                    assign.executeUpdate();
                }
            }
            return session.login("grc-test-" + employeeId, TEST_PASSWORD.clone());
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to prepare authenticated test identity", e);
        }
    }

    // Most v1.3 tests use employee 101. Where they don't, use the first
    // registered employee from the test's isolated SQLite database.
    private static int defaultEmployee() {
        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT user_id FROM users ORDER BY CASE WHEN user_id=101 THEN 0 ELSE 1 END, user_id LIMIT 1");
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read test employee", e);
        }
        throw new IllegalStateException("No employee available in test fixture");
    }

    public static final class Risks extends RiskService {
        private static SessionManager prepare() { return new SessionManager(); }
        private final SessionManager session;
        public Risks() { this(prepare()); }
        private Risks(SessionManager s) { super(s); session = s; }
        @Override public String registerRisk(String title, String desc, int likelihood, int impact, int owner) {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.registerRisk(title, desc, likelihood, impact, owner);
        }
        @Override public List<Risk> getAllRisks() throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getAllRisks();
        }
        @Override public String changeRiskStatus(int id, String status, int actor) {
            if (!authenticate(session, actor, SecurityRole.CRO)) return "Acting employee not found.";
            return super.changeRiskStatus(id, status);
        }
        @Override public String changeRiskOwner(int id, int owner, int actor) {
            if (!authenticate(session, actor, SecurityRole.CRO)) return "Acting employee not found.";
            return super.changeRiskOwner(id, owner);
        }
    }

    public static final class Controls extends ControlService {
        private final SessionManager session;
        public Controls() { this(new SessionManager()); }
        private Controls(SessionManager s) { super(s); session=s; }
        @Override public String registerControl(int risk, String name, String objective,
                                                String type, int owner, String frequency) {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.registerControl(risk,name,objective,type,owner,frequency);
        }
        @Override public List<Control> getAllControls() throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getAllControls();
        }
        @Override public List<Control> getControlsByRisk(int risk) throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getControlsByRisk(risk);
        }
    }

    public static final class ControlTests extends ControlTestService {
        private final SessionManager session;
        public ControlTests() { this(new SessionManager()); }
        private ControlTests(SessionManager s) { super(s); session=s; }
        @Override public String registerControlTest(int control, String procedure, String period,
                  String results, String conclusion, int actor) {
            if (!authenticate(session, actor, SecurityRole.RISK_ANALYST)) return "Tester not found.";
            return super.registerControlTest(control,procedure,period,results,conclusion);
        }
        @Override public List<ControlTest> getTestsByControl(int control) throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getTestsByControl(control);
        }
    }

    public static final class EvidenceRecords extends EvidenceService {
        private final SessionManager session;
        public EvidenceRecords() { this(new SessionManager()); }
        private EvidenceRecords(SessionManager s) { super(s); session=s; }
        @Override public String registerEvidence(int test, String name, String source, String desc, String ref) {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.registerEvidence(test,name,source,desc,ref);
        }
        @Override public List<Evidence> getEvidenceByTest(int test) throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getEvidenceByTest(test);
        }
    }

    public static final class Findings extends FindingService {
        private final SessionManager session;
        public Findings() { this(new SessionManager()); }
        private Findings(SessionManager s) { super(s); session=s; }
        @Override public String registerFinding(int test, String title, String desc,
                                               String severity, int owner, String due) {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.registerFinding(test,title,desc,severity,owner,due);
        }
        @Override public List<Finding> getAllFindings() throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.RISK_ANALYST);
            return super.getAllFindings();
        }
    }

    public static final class Remediation extends RemediationActionService {
        private final SessionManager session;
        public Remediation() { this(new SessionManager()); }
        private Remediation(SessionManager s) { super(s); session=s; }
        @Override public String registerAction(int finding, String desc, int assignee, String due) {
            authenticate(session, defaultEmployee(), SecurityRole.IT_OPERATIONS_MANAGER);
            return super.registerAction(finding,desc,assignee,due);
        }
        @Override public String completeAction(int action, int actor, String ref) {
            if (!authenticate(session, actor, SecurityRole.IT_OPERATIONS_MANAGER)) return "Acting employee not found.";
            return super.completeAction(action,ref);
        }
        @Override public List<RemediationAction> getActionsByFinding(int finding) throws SQLException, IOException {
            authenticate(session, defaultEmployee(), SecurityRole.IT_OPERATIONS_MANAGER);
            return super.getActionsByFinding(finding);
        }
    }

    public static final class Reviews extends AssessmentReviewService {
        private final SessionManager session;
        public Reviews() { this(new SessionManager()); }
        private Reviews(SessionManager s) { super(s); session=s; }
        @Override public String reviewAssessment(int test, int actor, String decision, String evidence, String notes) {
            if (!authenticate(session, actor, SecurityRole.INDEPENDENT_REVIEWER))
                return "Review rejected: Reviewer is not registered.";
            return super.reviewAssessment(test,decision,evidence,notes);
        }
        @Override public AssessmentReview getReview(int test) throws SQLException, IOException {
            if (!session.isAuthenticated()) authenticate(session, defaultEmployee(), SecurityRole.INDEPENDENT_REVIEWER);
            return super.getReview(test);
        }
    }

    public static final class Verifications extends RemediationVerificationService {
        private final SessionManager session;
        public Verifications() { this(new SessionManager()); }
        private Verifications(SessionManager s) { super(s); session=s; }
        @Override public String verifyFinding(int finding, int actor, String decision, String evidence, String notes) {
            if (!authenticate(session, actor, SecurityRole.INDEPENDENT_REVIEWER))
                return "Verification rejected: Reviewer is not registered.";
            return super.verifyFinding(finding,decision,evidence,notes);
        }
        @Override public List<RemediationVerification> getVerificationHistory(int finding)
                throws SQLException, IOException {
            if (!session.isAuthenticated()) authenticate(session, defaultEmployee(), SecurityRole.INDEPENDENT_REVIEWER);
            return super.getVerificationHistory(finding);
        }
    }

    public static final class Closures extends FindingClosureService {
        private final SessionManager session;
        public Closures() { this(new SessionManager()); }
        private Closures(SessionManager s) { super(s); session=s; }
        @Override public String closeFinding(int finding, int actor, String notes) {
            if (!authenticate(session, actor, SecurityRole.CRO))
                return "Finding closure rejected: Closure employee is not registered.";
            return super.closeFinding(finding,notes);
        }
    }
}
