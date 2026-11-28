
package com.bankguard;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT DETAIL TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to test my detailed management reports.

import junit.framework.TestCase;

// I use my database manager and reporting repository.

import com.bankguard.database.DatabaseManager;
import com.bankguard.repository.ManagementReportDetailRepository;

import java.nio.file.Files;
import java.nio.file.Path;

import java.sql.Connection;
import java.sql.PreparedStatement;

import java.time.LocalDate;
import java.util.List;

// ============================================================
// MANAGEMENT REPORT DETAIL TEST CLASS
// ============================================================

public class ManagementReportDetailTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;
    private String previousDatabaseUrl;

    private ManagementReportDetailRepository reportRepository;

    // ========================================================
    // 2. PREPARING MY TEST DATABASE
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // I remember the original database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a separate database for each test.
        testDatabase = Files.createTempFile(
                "bankguard-report-detail-", ".db"
        );

        // I prevent my tests from changing bankguard.db.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // I prepare my database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(
                "Management reporting database setup failed.",
                manager.createTables()
        );

        // I register a fictional employee.
        executeUpdate(
                "INSERT INTO users " +
                "(user_id, name, role) " +
                "VALUES (101, 'Lerato', 'Risk Analyst')"
        );

        // I prepare the repository being tested.
        reportRepository =
                new ManagementReportDetailRepository();
    }

    // ========================================================
    // 3. TESTING HIGH-PRIORITY FINDINGS
    // ========================================================

    public void testHighPriorityFindings()
            throws Exception {

        // I prepare a fictional banking control assessment.
        prepareControlAssessment();

        // I create findings with different severity
        // ratings and statuses.

        registerFinding(
                301, "High", "Open",
                "Weak Account Recovery"
        );

        registerFinding(
                302, "Critical", "In Progress",
                "Unauthorised Access Weakness"
        );

        registerFinding(
                303, "Low", "Open",
                "Minor Documentation Weakness"
        );

        registerFinding(
                304, "High", "Closed",
                "Resolved Account Recovery Issue"
        );

        // I retrieve the serious unresolved findings.
        List<ManagementReportDetailRepository.HighPriorityFinding>
                findings = reportRepository.getHighPriorityFindings();

        // I expect only two findings.
        assertEquals(2, findings.size());

        // I expect Critical to appear before High.
        assertEquals(302, findings.get(0).findingId());

        assertEquals(
                "Critical",
                findings.get(0).severity()
        );

        assertEquals(301, findings.get(1).findingId());

        assertEquals(
                "High",
                findings.get(1).severity()
        );

        // I confirm management can identify the owner.
        assertEquals(
                "Lerato",
                findings.get(0).ownerName()
        );
    }

    // ========================================================
    // 4. TESTING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public void testOverdueRemediationActions()
            throws Exception {

        prepareControlAssessment();

        registerFinding(
                301, "High", "Open",
                "Weak Account Recovery"
        );

        // I register an overdue action.
        registerAction(
                401,
                "Open",
                LocalDate.now().minusDays(10)
        );

        // I register another overdue action.
        registerAction(
                402,
                "In Progress",
                LocalDate.now().minusDays(5)
        );

        // I register an action with a future deadline.
        registerAction(
                403,
                "Open",
                LocalDate.now().plusDays(10)
        );

        // I register a completed action whose
        // original deadline has passed.
        registerAction(
                404,
                "Completed",
                LocalDate.now().minusDays(20)
        );

        // I retrieve the overdue corrective actions.
        List<ManagementReportDetailRepository.OverdueAction>
                actions = reportRepository.getOverdueActions();

        // I expect only two incomplete overdue actions.
        assertEquals(2, actions.size());

        // I expect the oldest deadline to appear first.
        assertEquals(401, actions.get(0).actionId());

        assertEquals(402, actions.get(1).actionId());

        // I confirm management can see the assignee.
        assertEquals(
                "Lerato",
                actions.get(0).assignedEmployee()
        );

        assertEquals(
                "Open",
                actions.get(0).status()
        );
    }

    // ========================================================
    // 5. TESTING THE LATEST CONTROL ASSESSMENT
    // ========================================================

    public void testLatestControlAssessment()
            throws Exception {

        prepareControl();

        // I record the first control assessment.
        registerControlTest(
                201,
                "Ineffective"
        );

        // I record a second assessment.
        // The control now has a more recent result.
        registerControlTest(
                202,
                "Effective"
        );

        // I retrieve the control effectiveness report.
        List<ManagementReportDetailRepository.ControlEffectiveness>
                controls =
                        reportRepository.getControlEffectiveness();

        // I expect one registered control.
        assertEquals(1, controls.size());

        // I expect the repository to use the
        // assessment with the highest test ID.
        assertEquals(
                202,
                controls.get(0).latestTestId()
        );

        assertEquals(
                "Effective",
                controls.get(0).conclusion()
        );
    }

    // ========================================================
    // 6. TESTING CONTROLS WITHOUT ASSESSMENTS
    // ========================================================

    public void testControlWithoutAssessment()
            throws Exception {

        // I register a control without testing it.
        prepareControl();

        // I generate the effectiveness report.
        List<ManagementReportDetailRepository.ControlEffectiveness>
                controls =
                        reportRepository.getControlEffectiveness();

        // I expect the control to remain visible.
        assertEquals(1, controls.size());

        // I expect it to be classified as Not Tested.
        assertEquals(
                "Not Tested",
                controls.get(0).conclusion()
        );

        // I expect no control test ID.
        assertEquals(
                0,
                controls.get(0).latestTestId()
        );
    }

    // ========================================================
    // 7. TESTING EMPTY DETAILED REPORTS
    // ========================================================

    public void testEmptyDetailedReports()
            throws Exception {

        // I deliberately register no risks,
        // controls, findings or remediation actions.

        assertTrue(
                reportRepository
                        .getHighPriorityFindings()
                        .isEmpty()
        );

        assertTrue(
                reportRepository
                        .getOverdueActions()
                        .isEmpty()
        );

        assertTrue(
                reportRepository
                        .getControlEffectiveness()
                        .isEmpty()
        );
    }

    // ========================================================
    // 8. PREPARING A FICTIONAL BANKING RISK
    // ========================================================

    private void prepareRisk() throws Exception {

        // I register a simulated customer account
        // takeover risk for Ubuntu Digital Bank.

        executeUpdate(
                "INSERT INTO risks " +
                "(risk_id, title, description, " +
                "likelihood, impact, owner_id) " +
                "VALUES (201, 'Customer Account Takeover', " +
                "'Unauthorised access to accounts', " +
                "3, 5, 101)"
        );
    }

    // ========================================================
    // 9. PREPARING A SECURITY CONTROL
    // ========================================================

    private void prepareControl() throws Exception {

        prepareRisk();

        // I register the control used to reduce
        // customer account takeover risk.

        executeUpdate(
                "INSERT INTO grc_controls " +
                "(control_id, risk_id, control_name, " +
                "control_objective, control_type, " +
                "owner_id, frequency) VALUES " +
                "(101, 201, 'Account Recovery Verification', " +
                "'Verify customer identity', " +
                "'Preventive', 101, 'Every reset')"
        );
    }

    // ========================================================
    // 10. PREPARING A CONTROL ASSESSMENT
    // ========================================================

    private void prepareControlAssessment()
            throws Exception {

        prepareControl();

        // I register a test identifying a weakness.
        registerControlTest(
                201,
                "Ineffective"
        );
    }

    // ========================================================
    // 11. REGISTERING A CONTROL TEST
    // ========================================================

    private void registerControlTest(
            int testId,
            String conclusion) throws Exception {

        String sql =
                "INSERT INTO grc_control_tests " +
                "(test_id, control_id, test_procedure, " +
                "assessment_period, test_results, " +
                "conclusion, tested_by) " +
                "VALUES (?, 101, ?, ?, ?, ?, 101)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, testId);

            stmt.setString(
                    2,
                    "Test customer account recovery"
            );

            stmt.setString(
                    3,
                    "November 2026"
            );

            stmt.setString(
                    4,
                    "Simulated account recovery test results"
            );

            stmt.setString(5, conclusion);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 12. REGISTERING A FICTIONAL FINDING
    // ========================================================

    private void registerFinding(
            int findingId,
            String severity,
            String status,
            String title) throws Exception {

        String sql =
                "INSERT INTO grc_findings " +
                "(finding_id, test_id, finding_title, " +
                "finding_description, severity, " +
                "owner_id, due_date, status) " +
                "VALUES (?, 201, ?, ?, ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, findingId);

            stmt.setString(2, title);

            stmt.setString(
                    3,
                    "Simulated banking security weakness"
            );

            stmt.setString(4, severity);

            stmt.setString(
                    5,
                    LocalDate.now().plusDays(30).toString()
            );

            stmt.setString(6, status);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 13. REGISTERING A REMEDIATION ACTION
    // ========================================================

    private void registerAction(
            int actionId,
            String status,
            LocalDate dueDate) throws Exception {

        String sql =
                "INSERT INTO grc_remediation_actions " +
                "(action_id, finding_id, " +
                "action_description, assigned_to, " +
                "due_date, status) " +
                "VALUES (?, 301, ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, actionId);

            stmt.setString(
                    2,
                    "Strengthen account recovery verification"
            );

            stmt.setString(
                    3,
                    dueDate.toString()
            );

            stmt.setString(4, status);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 14. EXECUTING MY TEST SQL
    // ========================================================

    private void executeUpdate(String sql) throws Exception {

        // I execute SQL statements against my
        // temporary test database only.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 15. CLEANING UP MY TEST DATABASE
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
}