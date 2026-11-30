
package com.bankguard;

// ============================================================
// BANKGUARD v1.2 - COMPLETE BANKING GRC WORKFLOW TEST
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I import JUnit to test my banking GRC workflow.
import junit.framework.TestCase;

// I import my database connection.
import com.bankguard.database.DatabaseManager;

// I import my business services.
import com.bankguard.service.ControlTestService;
import com.bankguard.service.EvidenceService;
import com.bankguard.service.AssessmentReviewService;
import com.bankguard.service.FindingService;
import com.bankguard.service.RemediationActionService;
import com.bankguard.service.RemediationVerificationService;
import com.bankguard.service.FindingClosureService;



// I import Java tools for my temporary database.
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;

public class BankingGrcWorkflowTest extends TestCase {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private static final String DATABASE_PROPERTY =
            "bankguard.db.url";

    // I assign separate roles to my fictional employees.
    private static final int ANALYST_ID = 101;
    private static final int IT_EMPLOYEE_ID = 102;
    private static final int REVIEWER_ID = 103;
    private static final int CLOSURE_OFFICER_ID = 104;

    private static final int RISK_ID = 201;
    private static final int CONTROL_ID = 301;

    private Path testDatabase;
    private String previousDatabaseUrl;

    private ControlTestService controlTestService;
    private EvidenceService evidenceService;
    private AssessmentReviewService assessmentReviewService;
    private FindingService findingService;
    private RemediationActionService actionService;
    private RemediationVerificationService verificationService;
    private FindingClosureService closureService;

    // ========================================================
    // 2. PREPARING MY TEST ENVIRONMENT
    // ========================================================

    @Override
    protected void setUp() throws Exception {

        super.setUp();

        // I remember the normal database setting.
        previousDatabaseUrl =
                System.getProperty(DATABASE_PROPERTY);

        // I create a temporary database for this simulation.
        testDatabase = Files.createTempFile(
                "bankguard-full-workflow-", ".db");

        // I keep my simulated records separate
        // from the normal BankGuard database.
        System.setProperty(
                DATABASE_PROPERTY,
                "jdbc:sqlite:" + testDatabase.toAbsolutePath()
        );

        // I prepare the database tables.
        DatabaseManager manager = new DatabaseManager();

        assertTrue(
                "BankGuard test database setup failed.",
                manager.createTables()
        );

        // I prepare fictional employees, an IT risk
        // and an account recovery security control.
        prepareBankingScenario();

        // I initialise my GRC services.
        controlTestService = new AuthenticatedLegacyTestServices.ControlTests();

        evidenceService = new AuthenticatedLegacyTestServices.EvidenceRecords();

        assessmentReviewService =
                new AuthenticatedLegacyTestServices.Reviews();

        findingService = new AuthenticatedLegacyTestServices.Findings();

        actionService = new AuthenticatedLegacyTestServices.Remediation();

        verificationService =
                new AuthenticatedLegacyTestServices.Verifications();

        closureService = new AuthenticatedLegacyTestServices.Closures();
    }

    // ========================================================
    // 3. PREPARING FICTIONAL BANKING RECORDS
    // ========================================================

    private void prepareBankingScenario() throws Exception {

        try (Connection conn = DatabaseManager.connect()) {

            // ========== REGISTER EMPLOYEES ==========

            String employeeSql =
                    "INSERT INTO users " +
                    "(user_id, name, role) VALUES (?, ?, ?)";

            try (PreparedStatement stmt =
                    conn.prepareStatement(employeeSql)) {

                insertEmployee(
                        stmt,
                        ANALYST_ID,
                        "GRC Analyst",
                        "Risk Analyst"
                );

                insertEmployee(
                        stmt,
                        IT_EMPLOYEE_ID,
                        "IT Operations Employee",
                        "IT Operations"
                );

                insertEmployee(
                        stmt,
                        REVIEWER_ID,
                        "Independent GRC Reviewer",
                        "GRC Manager"
                );

                insertEmployee(
                        stmt,
                        CLOSURE_OFFICER_ID,
                        "Finding Closure Officer",
                        "Risk Manager"
                );
            }

            // ========== REGISTER A BANKING RISK ==========

            String riskSql =
                    "INSERT INTO risks " +
                    "(risk_id, title, description, " +
                    "likelihood, impact, owner_id) " +
                    "VALUES (?, ?, ?, ?, ?, ?)";

            try (PreparedStatement stmt =
                    conn.prepareStatement(riskSql)) {

                stmt.setInt(1, RISK_ID);

                stmt.setString(2,
                        "Customer Account Takeover");

                stmt.setString(3,
                        "Customers may experience " +
                        "unauthorised account access");

                stmt.setInt(4, 3);
                stmt.setInt(5, 5);
                stmt.setInt(6, ANALYST_ID);

                stmt.executeUpdate();
            }

            // ========== REGISTER A SECURITY CONTROL ==========

            String controlSql =
                    "INSERT INTO grc_controls " +
                    "(control_id, risk_id, control_name, " +
                    "control_objective, control_type, " +
                    "owner_id, frequency) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement stmt =
                    conn.prepareStatement(controlSql)) {

                stmt.setInt(1, CONTROL_ID);
                stmt.setInt(2, RISK_ID);

                stmt.setString(3,
                        "Customer Account Recovery Verification");

                stmt.setString(4,
                        "Verify customer identity before " +
                        "allowing password resets");

                stmt.setString(5, "Preventive");

                stmt.setInt(6, IT_EMPLOYEE_ID);

                stmt.setString(7,
                        "Every account recovery request");

                stmt.executeUpdate();
            }
        }
    }

    // ========================================================
    // 4. TESTING THE COMPLETE BANKING GRC LIFECYCLE
    // ========================================================

    public void testCompleteBankingGrcWorkflow()
            throws Exception {

        // ====================================================
        // STAGE 1 - CONTROL ASSESSMENT
        // ====================================================

        // I simulate testing four account recovery cases.
        // Three pass and one fails due to weak verification.

        String assessmentResult =
                controlTestService.registerControlTest(
                        CONTROL_ID,
                        "Test four simulated account " +
                        "recovery scenarios",
                        "November 2026",
                        "Three scenarios passed. " +
                        "One failed because publicly " +
                        "available information was accepted.",
                        "Ineffective",
                        ANALYST_ID
                );

        assertTrue(
                assessmentResult,
                assessmentResult.contains(
                        "Control test recorded successfully")
        );

        // I retrieve the assessment ID created by BankGuard.
        int testId = getLatestControlTestId();

        assertTrue(testId > 0);

        // ====================================================
        // STAGE 2 - REGISTER ASSESSMENT EVIDENCE
        // ====================================================

        // I record a fictional reference to the assessment
        // evidence. No real customer information is used.

        String evidenceResult =
                evidenceService.registerEvidence(
                        testId,
                        "Account Recovery Testing Results",
                        "Simulated Security Control Test",
                        "Four fictional account recovery " +
                        "scenarios, including one failure",
                        "ACCT-RECOVERY-TEST-001"
                );

        assertTrue(
                evidenceResult,
                evidenceResult.contains(
                        "Evidence reference registered successfully")
        );

        // ====================================================
        // STAGE 3 - INDEPENDENT ASSESSMENT REVIEW
        // ====================================================

        // I use a different employee to review
        // the analyst's control assessment.

        String assessmentReviewResult =
                assessmentReviewService.reviewAssessment(
                        testId,
                        REVIEWER_ID,
                        "Approved",
                        "The simulated test observations " +
                        "support the ineffective conclusion",
                        "The identified weakness should " +
                        "be recorded as a formal finding"
                );

        assertTrue(
                assessmentReviewResult,
                assessmentReviewResult.contains(
                        "Decision: Approved")
        );

        // ====================================================
        // STAGE 4 - REGISTER THE FINDING
        // ====================================================

        // I record the weakness identified during testing.

        String findingResult =
                findingService.registerFinding(
                        testId,
                        "Weak Customer Account Recovery",
                        "Password resets can be approved " +
                        "using publicly available information",
                        "High",
                        ANALYST_ID,
                        futureDate()
                );

        assertEquals(
                "Finding registered successfully!",
                findingResult
        );

        // I retrieve the finding ID.
        int findingId = getLatestFindingId();

        assertTrue(findingId > 0);

        // I confirm the finding is initially open.
        assertEquals(
                "Open",
                getFindingStatus(findingId)
        );

        // ====================================================
        // STAGE 5 - ASSIGN CORRECTIVE ACTION
        // ====================================================

        // I assign responsibility for strengthening
        // identity verification to IT Operations.

        String actionResult =
                actionService.registerAction(
                        findingId,
                        "Introduce stronger identity " +
                        "verification for password resets",
                        IT_EMPLOYEE_ID,
                        futureDate()
                );

        assertEquals(
                "Remediation action registered successfully!",
                actionResult
        );

        // I retrieve the corrective action ID.
        int actionId = getLatestActionId();

        assertTrue(actionId > 0);

        // ====================================================
        // STAGE 6 - COMPLETE REMEDIATION
        // ====================================================

        // I simulate IT completing the corrective action.
        // I record a fictional retest evidence reference.

        String completionResult =
                actionService.completeAction(
                        actionId,
                        IT_EMPLOYEE_ID,
                        "ACCOUNT-RECOVERY-RETEST-001"
                );

        assertTrue(
                completionResult,
                completionResult.contains(
                        "Remediation action marked as completed")
        );

        // I confirm the action is completed.
        assertEquals(
                "Completed",
                getActionStatus(actionId)
        );

        // ====================================================
        // STAGE 7 - INDEPENDENT VERIFICATION
        // ====================================================

        // I record a review by someone who did not
        // own the finding or perform corrective work.

        String verificationResult =
                verificationService.verifyFinding(
                        findingId,
                        REVIEWER_ID,
                        "Verified",
                        "The simulated retest reference " +
                        "supports the reported improvement",
                        "The documented remediation is " +
                        "sufficient for this simulation"
                );

        assertTrue(
                verificationResult,
                verificationResult.contains(
                        "Decision: Verified")
        );

        // I confirm verification alone does not
        // automatically close the finding.
        assertEquals(
                "Open",
                getFindingStatus(findingId)
        );

        // ====================================================
        // STAGE 8 - PROTECT VERIFIED REMEDIATION
        // ====================================================

        // I attempt to add more corrective work
        // after the independent review.

        String lateActionResult =
                actionService.registerAction(
                        findingId,
                        "Additional unverified corrective work",
                        IT_EMPLOYEE_ID,
                        futureDate()
                );

        // I expect the governance rule to reject this.
        assertEquals(
                "Remediation action was not registered.",
                lateActionResult
        );

        // I confirm only one corrective action exists.
        assertEquals(
                1,
                actionService.getActionsByFinding(
                        findingId).size()
        );

        // ====================================================
        // STAGE 9 - FORMAL FINDING CLOSURE
        // ====================================================

        // I record the final closure decision
        // using a separate registered employee.

        String closureResult =
                closureService.closeFinding(
                        findingId,
                        CLOSURE_OFFICER_ID,
                        "The documented corrective action " +
                        "was completed and independently " +
                        "verified in this simulation"
                );

        assertTrue(
                closureResult,
                closureResult.contains(
                        "Finding closed successfully")
        );

        // ====================================================
        // STAGE 10 - VERIFY SAVED RECORDS
        // ====================================================

        // I confirm the finding is closed.
        assertEquals(
                "Closed",
                getFindingStatus(findingId)
        );

        // I confirm a closure record exists.
        assertEquals(
                1,
                countRecords(
                        "grc_finding_closures",
                        "finding_id",
                        findingId
                )
        );

        // I confirm the verification is preserved.
        assertEquals(
                1,
                countRecords(
                        "grc_remediation_verifications",
                        "finding_id",
                        findingId
                )
        );

        // I confirm the finding remains in the register.
        assertEquals(
                1,
                countRecords(
                        "grc_findings",
                        "finding_id",
                        findingId
                )
        );

        // ========== OUTPUT ==========

        System.out.println();
        System.out.println(
                "==========================================");
        System.out.println(
                "BANKGUARD BANKING GRC SIMULATION PASSED");
        System.out.println(
                "==========================================");
        System.out.println(
                "Risk: Customer Account Takeover");
        System.out.println(
                "Finding: Weak Customer Account Recovery");
        System.out.println(
                "Severity: High");
        System.out.println(
                "Remediation: Completed");
        System.out.println(
                "Independent Verification: Verified");
        System.out.println(
                "Finding Status: Closed");
        System.out.println(
                "==========================================");
    }

    // ========================================================
    // 5. INSERTING FICTIONAL EMPLOYEES
    // ========================================================

    private void insertEmployee(
            PreparedStatement stmt,
            int employeeId,
            String name,
            String role) throws Exception {

        stmt.setInt(1, employeeId);
        stmt.setString(2, name);
        stmt.setString(3, role);

        stmt.executeUpdate();
    }

    // ========================================================
    // 6. RETRIEVING THE LATEST CONTROL ASSESSMENT ID
    // ========================================================

    private int getLatestControlTestId() throws Exception {

        return getLatestId(
                "SELECT MAX(test_id) FROM grc_control_tests");
    }

    // ========================================================
    // 7. RETRIEVING THE LATEST FINDING ID
    // ========================================================

    private int getLatestFindingId() throws Exception {

        return getLatestId(
                "SELECT MAX(finding_id) FROM grc_findings");
    }

    // ========================================================
    // 8. RETRIEVING THE LATEST ACTION ID
    // ========================================================

    private int getLatestActionId() throws Exception {

        return getLatestId(
                "SELECT MAX(action_id) " +
                "FROM grc_remediation_actions");
    }

    // ========================================================
    // 9. READING A GENERATED ID
    // ========================================================

    private int getLatestId(String sql) throws Exception {

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql);
             ResultSet results = stmt.executeQuery()) {

            assertTrue(results.next());

            return results.getInt(1);
        }
    }

    // ========================================================
    // 10. CHECKING A FINDING STATUS
    // ========================================================

    private String getFindingStatus(int findingId)
            throws Exception {

        String sql =
                "SELECT status FROM grc_findings " +
                "WHERE finding_id = ?";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, findingId);

            try (ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                return results.getString("status");
            }
        }
    }

    // ========================================================
    // 11. CHECKING AN ACTION STATUS
    // ========================================================

    private String getActionStatus(int actionId)
            throws Exception {

        String sql =
                "SELECT status FROM grc_remediation_actions " +
                "WHERE action_id = ?";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, actionId);

            try (ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                return results.getString("status");
            }
        }
    }

    // ========================================================
    // 12. COUNTING SAVED RECORDS
    // ========================================================

    private int countRecords(
            String tableName,
            String idColumn,
            int recordId) throws Exception {

        // I only call this helper with fixed table
        // and column names defined inside my test.

        String sql =
                "SELECT COUNT(*) FROM " + tableName +
                " WHERE " + idColumn + " = ?";

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, recordId);

            try (ResultSet results = stmt.executeQuery()) {

                assertTrue(results.next());

                return results.getInt(1);
            }
        }
    }

    // ========================================================
    // 13. PREPARING A FUTURE REMEDIATION DEADLINE
    // ========================================================

    private String futureDate() {

        return LocalDate.now()
                .plusDays(30)
                .toString();
    }

    // ========================================================
    // 14. CLEANING UP THE TEST DATABASE
    // ========================================================

    @Override
    protected void tearDown() throws Exception {

        try {

            // I restore the normal database setting.
            if (previousDatabaseUrl == null) {

                System.clearProperty(DATABASE_PROPERTY);

            } else {

                System.setProperty(
                        DATABASE_PROPERTY,
                        previousDatabaseUrl);
            }

            // I remove only temporary test files.
            if (testDatabase != null) {

                Files.deleteIfExists(testDatabase);

                Files.deleteIfExists(Path.of(
                        testDatabase.toString() + "-wal"));

                Files.deleteIfExists(Path.of(
                        testDatabase.toString() + "-shm"));
            }

        } finally {

            super.tearDown();
        }
    }
}
