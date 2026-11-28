
package com.bankguard;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to check my management reporting results.

import junit.framework.TestCase;

// I connect to BankGuard using a temporary test database.

import com.bankguard.database.DatabaseManager;
import com.bankguard.repository.ManagementReportRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDate;

public class ManagementReportTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private Path testDatabase;
    private String previousDatabaseUrl;

    private ManagementReportRepository reportRepository;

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
                "bankguard-report-test-", ".db");

        // I protect my normal banking records.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // I prepare all BankGuard database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(
                "Reporting test database setup failed.",
                manager.createTables()
        );

        // I initialise the management report repository.
        reportRepository = new ManagementReportRepository();

        // I register one fictional employee to own
        // the risks and controls used by my tests.
        executeUpdate(
                "INSERT INTO users " +
                "(user_id, name, role) " +
                "VALUES (101, 'GRC Analyst', 'Risk Analyst')"
        );
    }

    // ========================================================
    // 3. TESTING TOTAL REGISTERED RISKS
    // ========================================================

    public void testTotalRegisteredRisks() throws Exception {

        // I register two fictional banking risks.

        registerRisk(
                201,
                "Customer Account Takeover"
        );

        registerRisk(
                202,
                "Unauthorised Database Access"
        );

        // I expect the report to count both risks.

        assertEquals(
                2,
                reportRepository.getTotalRisks()
        );
    }

    // ========================================================
    // 4. TESTING HIGH-SEVERITY OPEN FINDINGS
    // ========================================================

    public void testHighRiskOpenFindings() throws Exception {

        prepareControlAssessment();

        // I register four findings with different
        // severity ratings and statuses.

        registerFinding(301, "High", "Open");

        registerFinding(302, "Critical", "In Progress");

        registerFinding(303, "Low", "Open");

        registerFinding(304, "High", "Closed");

        // I expect only the two unresolved
        // High and Critical findings to be counted.

        assertEquals(
                2,
                reportRepository.getHighRiskFindings()
        );
    }

    // ========================================================
    // 5. TESTING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public void testOverdueRemediationActions()
            throws Exception {

        prepareControlAssessment();

        registerFinding(301, "High", "Open");

        // I register an incomplete action
        // with a deadline that has passed.

        registerAction(
                401,
                301,
                "Open",
                LocalDate.now().minusDays(5)
        );

        // I register an incomplete action
        // with a deadline in the future.

        registerAction(
                402,
                301,
                "Open",
                LocalDate.now().plusDays(10)
        );

        // I register a completed action with
        // an old deadline. It must not be overdue.

        registerAction(
                403,
                301,
                "Completed",
                LocalDate.now().minusDays(3)
        );

        assertEquals(
                1,
                reportRepository.getOverdueActions()
        );
    }

    // ========================================================
    // 6. TESTING COMPLETED REMEDIATION ACTIONS
    // ========================================================

    public void testCompletedRemediationActions()
            throws Exception {

        prepareControlAssessment();

        registerFinding(301, "High", "Open");

        registerAction(
                401, 301, "Completed",
                LocalDate.now().minusDays(1)
        );

        registerAction(
                402, 301, "Completed",
                LocalDate.now().plusDays(5)
        );

        registerAction(
                403, 301, "Open",
                LocalDate.now().plusDays(10)
        );

        // I expect the two completed actions
        // to appear in the management report.

        assertEquals(
                2,
                reportRepository.getCompletedActions()
        );
    }

    // ========================================================
    // 7. TESTING FINDINGS AWAITING VERIFICATION
    // ========================================================

    public void testFindingsAwaitingVerification()
            throws Exception {

        prepareControlAssessment();

        registerFinding(301, "High", "Open");

        // I simulate completed corrective work.

        registerAction(
                401,
                301,
                "Completed",
                LocalDate.now().plusDays(10)
        );

        // I have not recorded independent verification.

        assertEquals(
                1,
                reportRepository.getAwaitingVerification()
        );
    }

    // ========================================================
    // 8. TESTING REJECTED VERIFICATION
    // ========================================================

    public void testRejectedVerificationStillRequiresReview()
            throws Exception {

        prepareControlAssessment();

        registerFinding(301, "High", "Open");

        registerAction(
                401,
                301,
                "Completed",
                LocalDate.now().plusDays(10)
        );

        // I simulate an independent reviewer
        // rejecting the completed corrective work.

        executeUpdate(
                "INSERT INTO grc_remediation_verifications " +
                "(finding_id, reviewer_id, decision, " +
                "evidence_assessment, verification_notes) " +
                "VALUES (301, 101, 'Rejected', " +
                "'Evidence did not prove effectiveness', " +
                "'Corrective work requires further review')"
        );

        // I expect the finding to remain in the
        // report because verification has not succeeded.

        assertEquals(
                1,
                reportRepository.getAwaitingVerification()
        );
    }

    // ========================================================
    // 9. TESTING EMPTY MANAGEMENT REPORTS
    // ========================================================

    public void testEmptyManagementReport()
            throws Exception {

        // I have no risks, findings or actions
        // in this temporary database.

        assertEquals(
                0,
                reportRepository.getTotalRisks()
        );

        assertEquals(
                0,
                reportRepository.getHighRiskFindings()
        );

        assertEquals(
                0,
                reportRepository.getOverdueActions()
        );

        assertEquals(
                0,
                reportRepository.getCompletedActions()
        );

        assertEquals(
                0,
                reportRepository.getAwaitingVerification()
        );
    }

    // ========================================================
    // 10. REGISTERING A FICTIONAL RISK
    // ========================================================

    private void registerRisk(int riskId, String title)
            throws Exception {

        String sql =
                "INSERT INTO risks " +
                "(risk_id, title, description, " +
                "likelihood, impact, owner_id) " +
                "VALUES (?, ?, ?, 3, 5, 101)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, riskId);
            stmt.setString(2, title);

            stmt.setString(
                    3,
                    "Simulated banking technology risk"
            );

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 11. PREPARING A CONTROL ASSESSMENT
    // ========================================================

    private void prepareControlAssessment()
            throws Exception {

        // I first register the banking risk.
        registerRisk(
                201,
                "Customer Account Takeover"
        );

        // I create a preventive banking control.
        executeUpdate(
                "INSERT INTO grc_controls " +
                "(control_id, risk_id, control_name, " +
                "control_objective, control_type, " +
                "owner_id, frequency) " +
                "VALUES (101, 201, " +
                "'Account Recovery Verification', " +
                "'Verify customer identity', " +
                "'Preventive', 101, 'Every reset')"
        );

        // I record an ineffective control assessment.
        executeUpdate(
                "INSERT INTO grc_control_tests " +
                "(test_id, control_id, test_procedure, " +
                "assessment_period, test_results, " +
                "conclusion, tested_by) " +
                "VALUES (201, 101, " +
                "'Test customer recovery', " +
                "'November 2026', " +
                "'Weak verification identified', " +
                "'Ineffective', 101)"
        );
    }

    // ========================================================
    // 12. REGISTERING A FICTIONAL FINDING
    // ========================================================

    private void registerFinding(
            int findingId,
            String severity,
            String status) throws Exception {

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

            stmt.setString(
                    2,
                    "Account Recovery Finding " + findingId
            );

            stmt.setString(
                    3,
                    "Simulated banking control weakness"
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
            int findingId,
            String status,
            LocalDate dueDate) throws Exception {

        String sql =
                "INSERT INTO grc_remediation_actions " +
                "(action_id, finding_id, " +
                "action_description, assigned_to, " +
                "due_date, status) " +
                "VALUES (?, ?, ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, actionId);
            stmt.setInt(2, findingId);

            stmt.setString(
                    3,
                    "Strengthen customer identity verification"
            );

            stmt.setString(4, dueDate.toString());

            stmt.setString(5, status);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 14. EXECUTING MY TEST SQL
    // ========================================================

    private void executeUpdate(String sql) throws Exception {

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 15. CLEANING UP MY TEMPORARY DATABASE
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the normal database configuration.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete the temporary test records.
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
