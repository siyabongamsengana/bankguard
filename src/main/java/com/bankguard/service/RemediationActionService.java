
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED REMEDIATION ACTION SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I reuse my existing remediation model and repositories.
import com.bankguard.model.RemediationAction;
import com.bankguard.repository.RemediationActionRepository;
import com.bankguard.repository.EmployeeRepository;

// I use the authenticated session and security permissions.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class RemediationActionService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final RemediationActionRepository actionRepository;
    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public RemediationActionService(SessionManager sessions) {

        // ========== VALIDATION ==========

        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        actionRepository = new RemediationActionRepository();
        employeeRepository = new EmployeeRepository();

        authorization = new AuthorizationService(sessions);
    }

    // ========================================================
    // 3. TEMPORARY LEGACY CONSTRUCTOR
    // ========================================================

    @Deprecated
    public RemediationActionService() {

        // I preserve this constructor so existing
        // dependencies can still be migrated.
        actionRepository = new RemediationActionRepository();
        employeeRepository = new EmployeeRepository();

        authorization = null;
    }

    // ========================================================
    // 4. REGISTERING CORRECTIVE ACTIONS
    // ========================================================

    public String registerAction(
            int findingId,
            String description,
            int assignedTo,
            String dueDate) {

        // ========== DECLARATIONS ==========

        LocalDate deadline;
        int rowsInserted;

        // ========== VALIDATION ==========

        // I require a signed-in employee with
        // permission to manage remediation work.
        if (authorization == null) {

            return "Remediation rejected: authentication required.";
        }

        authorization.requirePermission(
                Permission.MANAGE_REMEDIATION
        );

        if (findingId <= 0) {

            return "Invalid finding ID.";
        }

        if (assignedTo <= 0) {

            return "Invalid assigned employee ID.";
        }

        if (description == null || description.isBlank()) {

            return "Action description is required.";
        }

        if (description.trim().length() > 3000) {

            return "Action description cannot exceed "
                    + "3000 characters.";
        }

        if (dueDate == null || dueDate.isBlank()) {

            return "Action due date is required.";
        }

        try {

            deadline = LocalDate.parse(dueDate.trim());

        } catch (DateTimeParseException e) {

            return "Invalid due date. Use YYYY-MM-DD.";
        }

        if (deadline.isBefore(LocalDate.now())) {

            return "Action due date cannot be in the past.";
        }

        // ========== INITIALISATION ==========

        rowsInserted = 0;

        // ========== PROCESSING ==========

        try {

            // I confirm the finding exists.
            if (!actionRepository.findingExists(findingId)) {

                return "Finding not found. "
                        + "Register the finding first.";
            }

            // I confirm the assigned employee exists.
            if (!employeeRepository.employeeExists(
                    assignedTo)) {

                return "Assigned employee not found. "
                        + "Choose a registered employee.";
            }

            // I register the action and selected owner.
            rowsInserted = actionRepository.registerAction(
                    findingId,
                    description.trim(),
                    assignedTo,
                    deadline.toString()
            );

            // ========== OUTPUT ==========

            if (rowsInserted > 0) {

                return "Remediation action registered successfully!";
            }

            return "Remediation action was not registered.";

        } catch (SQLException | IOException e) {

            return "Remediation registration failed.";
        }
    }

    // ========================================================
    // 5. VIEWING REMEDIATION ACTIONS
    // ========================================================

    public List<RemediationAction> getActionsByFinding(
            int findingId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        if (findingId <= 0) {

            throw new IllegalArgumentException(
                    "Finding ID must be greater than zero."
            );
        }

        // ========== OUTPUT ==========

        return actionRepository.findActionsByFinding(
                findingId
        );
    }

    // ========================================================
    // 6. COMPLETING REMEDIATION SECURELY
    // ========================================================

    public String completeAction(
            int actionId,
            String evidenceReference) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity employee;
        int rowsUpdated;

        // ========== VALIDATION ==========

        if (authorization == null) {

            return "Completion rejected: authentication required.";
        }

        // I obtain the acting employee's identity
        // from the verified authentication session.
        employee = authorization.requirePermission(
                Permission.MANAGE_REMEDIATION
        );

        if (actionId <= 0) {

            return "Invalid remediation action ID.";
        }

        if (evidenceReference == null
                || evidenceReference.isBlank()) {

            return "Completion evidence is required.";
        }

        if (evidenceReference.trim().length() > 2000) {

            return "Completion evidence cannot exceed "
                    + "2000 characters.";
        }

        // ========== INITIALISATION ==========

        rowsUpdated = 0;

        // ========== PROCESSING ==========

        try {

            // I confirm the authenticated employee
            // still exists in the employee register.
            if (!employeeRepository.employeeExists(
                    employee.employeeId())) {

                return "Authenticated employee not found.";
            }

            // I let the existing repository verify:
            // 1. The remediation action exists.
            // 2. The signed-in employee is assigned.
            // 3. The action is not already completed.
            // 4. The linked finding is still open.
            //
            // I preserve the existing database rules.
            rowsUpdated = actionRepository.completeAction(
                    actionId,
                    employee.employeeId(),
                    evidenceReference.trim()
            );

            // ========== OUTPUT ==========

            if (rowsUpdated == 1) {

                return "Remediation action marked as completed! "
                        + "Independent verification is still "
                        + "required before finding closure.";
            }

            return "Completion rejected. The action may not "
                    + "exist, may belong to another employee, "
                    + "may already be completed, or its "
                    + "finding may be closed.";

        } catch (SQLException | IOException e) {

            return "Remediation completion failed.";
        }
    }

    // ========================================================
    // 7. BLOCKING MANUAL ACTING EMPLOYEE IDS
    // ========================================================

    @Deprecated
    public String completeAction(
            int actionId,
            int actingEmployeeId,
            String evidenceReference) {

        // I reject attempts to supply an employee
        // identity instead of proving it through login.
        return "Completion rejected: authentication required. "
                + "Use the authenticated workflow.";
    }
}
