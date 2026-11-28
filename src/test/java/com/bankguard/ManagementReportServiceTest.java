
package com.bankguard;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT SERVICE TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to test my management report service.

import junit.framework.TestCase;

import com.bankguard.database.DatabaseManager;
import com.bankguard.model.ManagementReport;
import com.bankguard.service.ManagementReportService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDate;

public class ManagementReportServiceTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;
    private String previousDatabaseUrl;

    private ManagementReportService reportService;

    // ========================================================
    // 2. PREPARING MY TEST DATABASE
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // I remember my normal database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a temporary database for this test.
        testDatabase = Files.createTempFile(
                "bankguard-report-service-", ".db"
        );

        // I keep test records separate from my real
        // BankGuard development database.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // I create all my database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(
                "Test database setup failed.",
                manager.createTables()
        );

        // I register a fictional GRC employee.
        executeUpdate(
                "INSERT INTO users " +
                "(user_id, name, role) VALUES " +
                "(101, 'GRC Analyst', 'Risk Analyst')"
        );

        // I initialise the service being tested.
        reportService = new ManagementReportService();
    }

    // ========================================================
    // 3. TESTING AN EMPTY MANAGEMENT REPORT
    // ========================================================

    public void testEmptyManagementReport() throws Exception {

        // I generate a report with no risk records.
        ManagementReport report =
                reportService.generateReport();

        // I expect every indicator to be zero.
        assertEquals(0, report.totalRisks());

        assertEquals(0, report.highRiskFindings());

        assertEquals(0, report.overdueActions());

        assertEquals(0, report.completedActions());

        assertEquals(0, report.awaitingVerification());
    }

    // ========================================================
    // 4. TESTING A COMPLETE MANAGEMENT REPORT
    // ========================================================

    public void testCompleteManagementReport()
            throws Exception {

        // I create fictional banking records.
        prepareBankingScenario();

        // I ask my service to generate one report.
        ManagementReport report =
                reportService.generateReport();

        // I expect two registered banking risks.
        assertEquals(2, report.totalRisks());

        // I expect two unresolved high-severity findings.
        assertEquals(2, report.highRiskFindings());

        // I expect one overdue corrective action.
        assertEquals(1, report.overdueActions());

        // I expect one completed corrective action.
        assertEquals(1, report.completedActions());

        // I expect one finding awaiting verification.
        assertEquals(1, report.awaitingVerification());
    }

    // ========================================================
    // 5. TESTING REJECTED REMEDIATION VERIFICATION
    // ========================================================

    public void testRejectedVerificationRemainsUnresolved()
            throws Exception {

        // I prepare the same simulated banking records.
        prepareBankingScenario();

        // I simulate a reviewer rejecting the remediation
        // for a finding whose actions were completed.
        executeUpdate(
                "INSERT INTO grc_remediation_verifications " +
                "(finding_id, reviewer_id, decision, " +
                "evidence_assessment, verification_notes) " +
                "VALUES (301, 101, 'Rejected', " +
                "'Evidence was insufficient', " +
                "'Further investigation is required')"
        );

        ManagementReport report =
                reportService.generateReport();

        // I expect the finding to remain awaiting
        // successful independent verification.
        assertEquals(1, report.awaitingVerification());

        // I also expect both serious findings
        // to remain unresolved.
        assertEquals(2, report.highRiskFindings());
    }

    // ========================================================
    // 6. TESTING NEGATIVE REPORTING VALUES
    // ========================================================

    public void testNegativeManagementTotalsAreRejected() {

        // I attempt to create a report containing
        // a negative number of registered risks.
        try {

            new ManagementReport(-1, 0, 0, 0, 0);

            fail("Negative reporting totals must be rejected.");

        } catch (IllegalArgumentException expected) {

            // I confirm my model prevents invalid totals.
            assertEquals(
                    "Management report totals cannot be negative.",
                    expected.getMessage()
            );
        }
    }

    // ========================================================
    // 7. PREPARING FICTIONAL BANKING DATA
    // ========================================================

    private void prepareBankingScenario() throws Exception {

        // ========== REGISTER RISKS ==========

        // I create two banking technology risks.
        executeUpdate(
                "INSERT INTO risks " +
                "(risk_id, title, description, likelihood, " +
                "impact, owner_id) VALUES " +
                "(201, 'Customer Account Takeover', " +
                "'Unauthorised customer access', 3, 5, 101)"
        );

        executeUpdate(
                "INSERT INTO risks " +
                "(risk_id, title, description, likelihood, " +
                "impact, owner_id) VALUES " +
                "(202, 'Unauthorised Database Access', " +
                "'Sensitive information exposure', 3, 5, 101)"
        );

        // ========== REGISTER CONTROL ==========

        // I record a control designed to protect
        // customers during password recovery.
        executeUpdate(
                "INSERT INTO grc_controls " +
                "(control_id, risk_id, control_name, " +
                "control_objective, control_type, " +
                "owner_id, frequency) VALUES " +
                "(101, 201, 'Account Recovery Verification', " +
                "'Verify customer identity', " +
                "'Preventive', 101, 'Every reset')"
        );

        // ========== REGISTER CONTROL TEST ==========

        // I simulate an ineffective control assessment.
        executeUpdate(
                "INSERT INTO grc_control_tests " +
                "(test_id, control_id, test_procedure, " +
                "assessment_period, test_results, " +
                "conclusion, tested_by) VALUES " +
                "(201, 101, 'Test customer recovery', " +
                "'November 2026', 'Weak verification identified', " +
                "'Ineffective', 101)"
        );

        // ========== REGISTER FINDINGS ==========

        // I create one High finding and one Critical finding.
        String dueDate =
                LocalDate.now().plusDays(30).toString();

        String findingSql =
                "INSERT INTO grc_findings " +
                "(finding_id, test_id, finding_title, " +
                "finding_description, severity, " +
                "owner_id, due_date, status) " +
                "VALUES (?, 201, ?, ?, ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(findingSql)) {

            insertFinding(
                    stmt, 301,
                    "Weak Account Recovery",
                    "High", "Open", dueDate
            );

            insertFinding(
                    stmt, 302,
                    "Insufficient Recovery Monitoring",
                    "Critical", "In Progress", dueDate
            );
        }

        // ========== REGISTER REMEDIATION ACTIONS ==========

        // I create one completed corrective action
        // and one overdue action that remains open.

        String actionSql =
                "INSERT INTO grc_remediation_actions " +
                "(action_id, finding_id, action_description, " +
                "assigned_to, due_date, status) " +
                "VALUES (?, ?, ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(actionSql)) {

            insertAction(
                    stmt, 401, 301,
                    "Completed",
                    LocalDate.now().minusDays(5).toString()
            );

            insertAction(
                    stmt, 402, 302,
                    "Open",
                    LocalDate.now().minusDays(10).toString()
            );
        }
    }

    // ========================================================
    // 8. INSERTING A FINDING
    // ========================================================

    private void insertFinding(
            PreparedStatement stmt,
            int findingId,
            String title,
            String severity,
            String status,
            String dueDate) throws Exception {

        stmt.setInt(1, findingId);
        stmt.setString(2, title);

        stmt.setString(
                3, "Simulated banking security weakness"
        );

        stmt.setString(4, severity);
        stmt.setString(5, dueDate);
        stmt.setString(6, status);

        stmt.executeUpdate();
    }

    // ========================================================
    // 9. INSERTING A REMEDIATION ACTION
    // ========================================================

    private void insertAction(
            PreparedStatement stmt,
            int actionId,
            int findingId,
            String status,
            String dueDate) throws Exception {

        stmt.setInt(1, actionId);
        stmt.setInt(2, findingId);

        stmt.setString(
                3, "Strengthen account recovery security"
        );

        stmt.setString(4, dueDate);
        stmt.setString(5, status);

        stmt.executeUpdate();
    }

    // ========================================================
    // 10. EXECUTING MY TEST SQL
    // ========================================================

    private void executeUpdate(String sql) throws Exception {

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 11. CLEANING UP MY TEST DATABASE
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore my original database setting.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete only the temporary database files.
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
}

