
package com.bankguard;

// ============================================================
// BANKGUARD v1.3 - CRO DASHBOARD INTEGRATION TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I test one complete dated management reporting snapshot
// using a separate temporary SQLite database.

import junit.framework.TestCase;

import com.bankguard.database.DatabaseManager;
import com.bankguard.model.ManagementDashboardSnapshot;
import com.bankguard.service.ManagementDashboardService;

import java.nio.file.Files;
import java.nio.file.Path;

import java.sql.Connection;
import java.sql.PreparedStatement;

import java.time.LocalDate;

public class ManagementDashboardServiceTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    private static final LocalDate REPORT_DATE =
            LocalDate.of(2026, 11, 28);

    private String previousDatabaseUrl;

    private Path testDatabase;

    private ManagementDashboardService service;

    // ========================================================
    // 2. PREPARING A SEPARATE TEST DATABASE
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // I remember my original database setting.

        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a temporary database.

        testDatabase = Files.createTempFile(
                "bankguard-dashboard-",
                ".db"
        );

        // I keep the simulated test records separate
        // from my normal BankGuard database.

        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // I create all the required database tables.

        assertTrue(
                "Test database setup failed.",
                new DatabaseManager().createTables()
        );

        // I register a fictional GRC employee.

        execute(
                "INSERT INTO users " +
                "(user_id, name, role) " +
                "VALUES (101, 'Lerato', 'GRC Analyst')"
        );

        // I prepare my dashboard service.

        service = new ManagementDashboardService();
    }

    // ========================================================
    // 3. TESTING AN EMPTY DASHBOARD
    // ========================================================

    public void testEmptyDashboard() throws Exception {

        // I generate a report without banking risks,
        // findings, corrective actions or controls.

        ManagementDashboardSnapshot report =
                service.generateDashboard(REPORT_DATE);

        // I confirm the correct report date.

        assertEquals(
                REPORT_DATE,
                report.asOfDate()
        );

        // I confirm all management indicators are zero.

        assertEquals(
                0,
                report.summary().totalRisks()
        );

        assertEquals(
                0,
                report.summary().highRiskFindings()
        );

        assertEquals(
                0,
                report.summary().overdueActions()
        );

        assertEquals(
                0,
                report.summary().completedActions()
        );

        assertEquals(
                0,
                report.summary().awaitingVerification()
        );

        // I confirm that no detailed records exist.

        assertTrue(
                report.highPriorityFindings().isEmpty()
        );

        assertTrue(
                report.overdueActions().isEmpty()
        );

        assertTrue(
                report.controlEffectiveness().isEmpty()
        );
    }

    // ========================================================
    // 4. TESTING HIGH-PRIORITY FINDINGS
    // ========================================================

    public void testPriorityFindingsMatchSummary()
            throws Exception {

        // I prepare a fictional banking control.

        seedControlAndTest();

        // I register four different findings.

        finding(301, "High", "Open");

        finding(302, "Critical", "In Progress");

        finding(303, "Low", "Open");

        finding(304, "High", "Closed");

        // I generate my management report.

        ManagementDashboardSnapshot report =
                service.generateDashboard(REPORT_DATE);

        // I expect one registered IT risk.

        assertEquals(
                1,
                report.summary().totalRisks()
        );

        // I expect two serious unresolved findings.

        assertEquals(
                2,
                report.summary().highRiskFindings()
        );

        // I check that the detailed list agrees
        // with the management summary.

        assertEquals(
                report.summary().highRiskFindings(),
                report.highPriorityFindings().size()
        );

        // I expect the Critical finding first.

        assertEquals(
                302,
                report.highPriorityFindings()
                        .get(0).findingId()
        );

        // I expect the High finding second.

        assertEquals(
                301,
                report.highPriorityFindings()
                        .get(1).findingId()
        );

        // I confirm the responsible employee appears.

        assertEquals(
                "Lerato",
                report.highPriorityFindings()
                        .get(0).ownerName()
        );
    }

    // ========================================================
    // 5. TESTING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public void testOverdueActionsMatchSummary()
            throws Exception {

        seedControlAndTest();

        finding(301, "High", "Open");

        // I create two overdue actions.

        action(
                401,
                301,
                "Open",
                REPORT_DATE.minusDays(10)
        );

        action(
                402,
                301,
                "In Progress",
                REPORT_DATE.minusDays(5)
        );

        // I create an action due today.

        action(
                403,
                301,
                "Open",
                REPORT_DATE
        );

        // I create a completed action.

        action(
                404,
                301,
                "Completed",
                REPORT_DATE.minusDays(20)
        );

        // I create an action with a future deadline.

        action(
                405,
                301,
                "Open",
                REPORT_DATE.plusDays(3)
        );

        // I generate my dashboard report.

        ManagementDashboardSnapshot report =
                service.generateDashboard(REPORT_DATE);

        // I expect two overdue actions.

        assertEquals(
                2,
                report.summary().overdueActions()
        );

        // I expect one completed action.

        assertEquals(
                1,
                report.summary().completedActions()
        );

        // I confirm the overdue list and summary agree.

        assertEquals(
                report.summary().overdueActions(),
                report.overdueActions().size()
        );

        // I expect actions sorted by oldest deadline.

        assertEquals(
                401,
                report.overdueActions().get(0).actionId()
        );

        assertEquals(
                402,
                report.overdueActions().get(1).actionId()
        );

        // I confirm management can identify the assignee.

        assertEquals(
                "Lerato",
                report.overdueActions()
                        .get(0).assignedEmployee()
        );
    }

    // ========================================================
    // 6. TESTING DATE-SPECIFIC REPORTING
    // ========================================================

    public void testReportDateChangesOverdueCount()
            throws Exception {

        seedControlAndTest();

        finding(301, "High", "Open");

        // I create an action due on the report date.

        action(
                401,
                301,
                "Open",
                REPORT_DATE
        );

        // I confirm it is not overdue on its due date.

        assertEquals(
                0,
                service.generateDashboard(REPORT_DATE)
                        .summary().overdueActions()
        );

        // I confirm it becomes overdue the following day.

        assertEquals(
                1,
                service.generateDashboard(
                        REPORT_DATE.plusDays(1)
                ).summary().overdueActions()
        );
    }

    // ========================================================
    // 7. TESTING FINDINGS AWAITING VERIFICATION
    // ========================================================

    public void testAwaitingVerificationNeedsCompletedActions()
            throws Exception {

        seedControlAndTest();

        // I register three findings.

        finding(301, "High", "Open");

        finding(302, "High", "Open");

        finding(303, "High", "Open");

        // I complete the corrective work for finding 301.

        action(
                401,
                301,
                "Completed",
                REPORT_DATE.plusDays(1)
        );

        // I leave finding 302's corrective work open.

        action(
                402,
                302,
                "Open",
                REPORT_DATE.plusDays(1)
        );

        // Finding 303 has no corrective actions.

        // I expect only finding 301 to be awaiting
        // independent verification.

        assertEquals(
                1,
                service.generateDashboard(REPORT_DATE)
                        .summary().awaitingVerification()
        );
    }

    // ========================================================
    // 8. TESTING REJECTED VERIFICATION
    // ========================================================

    public void testRejectedVerificationRemainsPending()
            throws Exception {

        seedControlAndTest();

        finding(301, "High", "Open");

        action(
                401,
                301,
                "Completed",
                REPORT_DATE.plusDays(1)
        );

        // I simulate rejected independent verification.

        verification(
                301,
                "Rejected"
        );

        // I expect the finding to remain pending.

        assertEquals(
                1,
                service.generateDashboard(REPORT_DATE)
                        .summary().awaitingVerification()
        );
    }

    // ========================================================
    // 9. TESTING SUCCESSFUL VERIFICATION
    // ========================================================

    public void testVerifiedFindingNotPending()
            throws Exception {

        seedControlAndTest();

        finding(301, "High", "Open");

        action(
                401,
                301,
                "Completed",
                REPORT_DATE.plusDays(1)
        );

        // I simulate successful independent verification.

        verification(
                301,
                "Verified"
        );

        // I confirm the finding no longer counts as
        // awaiting successful verification.

        assertEquals(
                0,
                service.generateDashboard(REPORT_DATE)
                        .summary().awaitingVerification()
        );
    }

    // ========================================================
    // 10. TESTING THE LATEST CONTROL ASSESSMENT
    // ========================================================

    public void testLatestControlAndUntestedControl()
            throws Exception {

        seedControlAndTest();

        // I create a newer assessment showing
        // that the control is now effective.

        execute(
                "INSERT INTO grc_control_tests " +
                "(test_id, control_id, test_procedure, " +
                "assessment_period, test_results, " +
                "conclusion, tested_by) VALUES " +
                "(202, 101, 'Retest', 'November 2026', " +
                "'Improved', 'Effective', 101)"
        );

        // I register a different control
        // that has not been assessed.

        execute(
                "INSERT INTO grc_controls " +
                "(control_id, risk_id, control_name, " +
                "control_objective, control_type, " +
                "owner_id, frequency) VALUES " +
                "(102, 201, 'Login Monitoring', " +
                "'Detect unusual logins', " +
                "'Detective', 101, 'Daily')"
        );

        // I retrieve the control effectiveness report.

        ManagementDashboardSnapshot report =
                service.generateDashboard(REPORT_DATE);

        // I expect two registered controls.

        assertEquals(
                2,
                report.controlEffectiveness().size()
        );

        // I confirm the newer assessment was selected.

        assertEquals(
                202,
                report.controlEffectiveness()
                        .get(0).latestTestId()
        );

        assertEquals(
                "Effective",
                report.controlEffectiveness()
                        .get(0).conclusion()
        );

        // I confirm the second control has no assessment.

        assertEquals(
                0,
                report.controlEffectiveness()
                        .get(1).latestTestId()
        );

        assertEquals(
                "Not Tested",
                report.controlEffectiveness()
                        .get(1).conclusion()
        );
    }

    // ========================================================
    // 11. TESTING READ-ONLY REPORT LISTS
    // ========================================================

    public void testReportListsAreReadOnly()
            throws Exception {

        seedControlAndTest();

        ManagementDashboardSnapshot report =
                service.generateDashboard(REPORT_DATE);

        // I attempt to change the returned list.

        try {

            report.controlEffectiveness().clear();

            fail(
                    "Dashboard lists must not be editable."
            );

        } catch (UnsupportedOperationException expected) {

            // I confirm the report cannot be
            // changed after generation.
        }
    }

    // ========================================================
    // 12. TESTING A MISSING REPORT DATE
    // ========================================================

    public void testMissingReportDateRejected()
            throws Exception {

        // I attempt to generate a report without a date.

        try {

            service.generateDashboard(null);

            fail("A report date must be required.");

        } catch (NullPointerException expected) {

            // I confirm that the date validation works.

            assertEquals(
                    "Report date is required.",
                    expected.getMessage()
            );
        }
    }

    // ========================================================
    // 13. CREATING A FICTIONAL BANKING CONTROL AND TEST
    // ========================================================

    private void seedControlAndTest() throws Exception {

        // ========== REGISTER BANKING RISK ==========

        execute(
                "INSERT INTO risks " +
                "(risk_id, title, description, " +
                "likelihood, impact, owner_id) VALUES " +
                "(201, 'Account Takeover', " +
                "'Customer access risk', 3, 5, 101)"
        );

        // ========== REGISTER SECURITY CONTROL ==========

        execute(
                "INSERT INTO grc_controls " +
                "(control_id, risk_id, control_name, " +
                "control_objective, control_type, " +
                "owner_id, frequency) VALUES " +
                "(101, 201, 'Account Recovery', " +
                "'Verify identity', 'Preventive', " +
                "101, 'Every reset')"
        );

        // ========== REGISTER CONTROL ASSESSMENT ==========

        execute(
                "INSERT INTO grc_control_tests " +
                "(test_id, control_id, test_procedure, " +
                "assessment_period, test_results, " +
                "conclusion, tested_by) VALUES " +
                "(201, 101, 'Recovery test', " +
                "'November 2026', 'Weak control', " +
                "'Ineffective', 101)"
        );
    }

    // ========================================================
    // 14. REGISTERING A FINDING
    // ========================================================

    private void finding(
            int id,
            String severity,
            String status) throws Exception {

        String sql =
                "INSERT INTO grc_findings " +
                "(finding_id, test_id, finding_title, " +
                "finding_description, severity, " +
                "owner_id, due_date, status) " +
                "VALUES (?, 201, ?, " +
                "'Simulated weakness', ?, 101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            stmt.setString(
                    2,
                    "Banking Finding " + id
            );

            stmt.setString(3, severity);

            stmt.setString(
                    4,
                    REPORT_DATE.plusDays(30).toString()
            );

            stmt.setString(5, status);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 15. REGISTERING A REMEDIATION ACTION
    // ========================================================

    private void action(
            int id,
            int findingId,
            String status,
            LocalDate dueDate) throws Exception {

        String sql =
                "INSERT INTO grc_remediation_actions " +
                "(action_id, finding_id, " +
                "action_description, assigned_to, " +
                "due_date, status) " +
                "VALUES (?, ?, 'Fix account recovery', " +
                "101, ?, ?)";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            stmt.setInt(2, findingId);

            stmt.setString(
                    3,
                    dueDate.toString()
            );

            stmt.setString(4, status);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 16. REGISTERING A VERIFICATION DECISION
    // ========================================================

    private void verification(
            int findingId,
            String decision) throws Exception {

        String sql =
                "INSERT INTO grc_remediation_verifications " +
                "(finding_id, reviewer_id, decision, " +
                "evidence_assessment, verification_notes) " +
                "VALUES (?, 101, ?, " +
                "'Simulated evidence', " +
                "'Reviewer decision')";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, findingId);

            stmt.setString(2, decision);

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 17. EXECUTING FIXED TEST-DATA SQL
    // ========================================================

    private void execute(String sql) throws Exception {

        // I execute SQL statements against
        // the temporary test database.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.executeUpdate();
        }
    }

    // ========================================================
    // 18. CLEANING UP MY TEMPORARY TEST DATABASE
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the original database setting.

            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl
                );
            }

            // I delete only the temporary test files.

            if (testDatabase != null) {

                Files.deleteIfExists(testDatabase);

                Files.deleteIfExists(Path.of(
                        testDatabase + "-wal"
                ));

                Files.deleteIfExists(Path.of(
                        testDatabase + "-shm"
                ));
            }

        } finally {

            super.tearDown();
        }
    }
}
