
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED CONTROL TEST SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing control assessment model and repository.
import com.bankguard.model.ControlTest;
import com.bankguard.model.Control;
import com.bankguard.repository.ControlTestRepository;
import com.bankguard.repository.EmployeeRepository;

// I verify the employee through the authentication session.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class ControlTestService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final ControlTestRepository testRepository;
    private final ControlService controlService;
    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public ControlTestService(SessionManager sessions) {

        // ========== VALIDATION ==========

        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        testRepository = new ControlTestRepository();
        controlService = new ControlService(sessions);
        employeeRepository = new EmployeeRepository();

        authorization = new AuthorizationService(sessions);
    }

    // ========================================================
    // 3. SUPPORTING LEGACY DEPENDENCIES
    // ========================================================

    @Deprecated
    public ControlTestService() {

        // I retain the constructor during migration.
        // It cannot authorise new control assessments.
        testRepository = new ControlTestRepository();
        controlService = new ControlService();
        employeeRepository = new EmployeeRepository();

        authorization = null;
    }

    // ========================================================
    // 4. RECORDING AN AUTHENTICATED CONTROL TEST
    // ========================================================

    public String registerControlTest(
            int controlId,
            String testProcedure,
            String assessmentPeriod,
            String testResults,
            String conclusion) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity employee;
        String validConclusion;
        int rowsInserted;

        // ========== VALIDATION ==========

        // I reject requests without a security context.
        if (authorization == null) {

            return "Control test rejected: "
                    + "authentication required.";
        }

        // I confirm the employee is authorised
        // to record control assessments.
        employee = authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        if (controlId <= 0) {

            return "Invalid control ID.";
        }

        if (testProcedure == null
                || testProcedure.isBlank()) {

            return "Test procedure is required.";
        }

        if (assessmentPeriod == null
                || assessmentPeriod.isBlank()) {

            return "Assessment period is required.";
        }

        if (testResults == null || testResults.isBlank()) {

            return "Test observations or results are required.";
        }

        if (testProcedure.trim().length() > 3000) {

            return "Test procedure cannot exceed "
                    + "3000 characters.";
        }

        if (assessmentPeriod.trim().length() > 150) {

            return "Assessment period cannot exceed "
                    + "150 characters.";
        }

        if (testResults.trim().length() > 5000) {

            return "Test results cannot exceed "
                    + "5000 characters.";
        }

        // ========== INITIALISATION ==========

        validConclusion = null;
        rowsInserted = 0;

        // ========== PROCESSING ==========

        // I only accept conclusions supported
        // by my existing BankGuard database.
        if (conclusion != null) {

            switch (conclusion.trim().toLowerCase()) {

                case "not tested" ->
                    validConclusion = "Not Tested";

                case "effective" ->
                    validConclusion = "Effective";

                case "ineffective" ->
                    validConclusion = "Ineffective";

                case "inconclusive" ->
                    validConclusion = "Inconclusive";

                default ->
                    validConclusion = null;
            }
        }

        if (validConclusion == null) {

            return "Invalid conclusion. Choose Not Tested, "
                    + "Effective, Ineffective or Inconclusive.";
        }

        // ========== DATABASE PROCESSING ==========

        try {

            // I confirm the selected control exists.
            if (!controlService.controlExists(controlId)) {

                return "Control not found. "
                        + "Register the control first.";
            }

            // I confirm the authenticated employee
            // still has a registered employee record.
            if (!employeeRepository.employeeExists(
                    employee.employeeId())) {

                return "Authenticated employee not found.";
            }

            // I store the verified employee as the tester.
            rowsInserted = testRepository.registerControlTest(
                    controlId,
                    testProcedure.trim(),
                    assessmentPeriod.trim(),
                    testResults.trim(),
                    validConclusion,
                    employee.employeeId()
            );

            // ========== OUTPUT ==========

            if (rowsInserted > 0) {

                return "Control test recorded successfully! "
                        + "Evidence supporting the conclusion "
                        + "must still be reviewed.";
            }

            return "Control test was not recorded.";

        } catch (SQLException | IOException e) {

            return "Control test registration failed.";
        }
    }

    // ========================================================
    // 5. BLOCKING THE OLD MANUAL TESTER ID METHOD
    // ========================================================

    @Deprecated
    public String registerControlTest(
            int controlId,
            String testProcedure,
            String assessmentPeriod,
            String testResults,
            String conclusion,
            int testedBy) {

        // I reject manual tester IDs because they
        // do not prove who performed the assessment.
        return "Control test rejected: "
                + "authentication required. "
                + "Use the authenticated workflow.";
    }

    // ========================================================
    // 6. VIEWING PREVIOUS CONTROL TESTS
    // ========================================================

    public List<ControlTest> getTestsByControl(int controlId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        // I require authenticated read permission.
        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        if (controlId <= 0) {

            throw new IllegalArgumentException(
                    "Control ID must be greater than zero."
            );
        }

        // ========== OUTPUT ==========

        return testRepository.findTestsByControl(controlId);
    }

    // ========================================================
    // 7. CHECKING WHETHER A CONTROL TEST EXISTS
    // ========================================================

    public boolean testExists(int testId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        if (testId <= 0) {

            return false;
        }

        // ========== PROCESSING ==========

        // I retain this internal lookup because other
        // existing BankGuard services depend on it.
        // It does not create or change any records.
        for (Control control :
                controlService.getAllControls()) {

            for (ControlTest test :
                    testRepository.findTestsByControl(
                            control.getControlId())) {

                if (test.getTestId() == testId) {

                    return true;
                }
            }
        }

        // ========== OUTPUT ==========

        return false;
    }
}
