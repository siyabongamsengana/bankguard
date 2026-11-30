
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED RISK MANAGEMENT SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing risk model and repositories.
import com.bankguard.model.Risk;
import com.bankguard.repository.RiskRepository;
import com.bankguard.repository.EmployeeRepository;

// I use authenticated sessions and permissions.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class RiskService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I manage the risk register in SQLite.
    private final RiskRepository riskRepository;

    // I verify employees selected as risk owners.
    private final EmployeeRepository employeeRepository;

    // I enforce permissions inside the service.
    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public RiskService(SessionManager sessions) {

        // ========== VALIDATION ==========

        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        riskRepository = new RiskRepository();
        employeeRepository = new EmployeeRepository();

        authorization = new AuthorizationService(sessions);
    }

    // ========================================================
    // 3. TEMPORARY LEGACY CONSTRUCTOR
    // ========================================================

    @Deprecated
    public RiskService() {

        // I retain this constructor for older classes
        // while the project is being migrated.
        //
        // It does not allow unauthenticated risk changes.
        riskRepository = new RiskRepository();
        employeeRepository = new EmployeeRepository();

        authorization = null;
    }

    // ========================================================
    // 4. REQUIRING A VALID SECURITY PERMISSION
    // ========================================================

    private SessionManager.Identity requirePermission(
            Permission permission) {

        // ========== VALIDATION ==========

        // I do not allow service operations without
        // an authenticated security context.
        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        // ========== OUTPUT ==========

        return authorization.requirePermission(permission);
    }

    // ========================================================
    // 5. REGISTERING AN IT RISK
    // ========================================================

    public String registerRisk(
            String title,
            String description,
            int likelihood,
            int impact,
            int ownerId) {

        // ========== VALIDATION ==========

        // I require an authorised Risk Analyst.
        requirePermission(Permission.REGISTER_RISK);

        // I require a title and description.
        if (title == null || title.isBlank()
                || description == null
                || description.isBlank()) {

            return "Risk name and description are required.";
        }

        // I only accept ratings from 1 to 5.
        if (likelihood < 1 || likelihood > 5
                || impact < 1 || impact > 5) {

            return "Likelihood and impact must be 1 to 5.";
        }

        // I require a valid risk owner.
        if (ownerId <= 0) {

            return "Invalid risk owner ID.";
        }

        // ========== PROCESSING ==========

        try {

            // I verify the selected risk owner exists.
            if (!employeeRepository.employeeExists(ownerId)) {

                return "Risk owner not found. "
                        + "Choose a registered employee.";
            }

            // I prevent duplicate risk titles.
            if (riskRepository.riskExists(title.trim())) {

                return "A risk with this name already exists.";
            }

            // I save the risk using my existing repository.
            riskRepository.saveRisk(
                    title.trim(),
                    description.trim(),
                    likelihood,
                    impact,
                    ownerId
            );

            // ========== OUTPUT ==========

            return "Risk registered successfully!";

        } catch (SQLException | IOException e) {

            return "Risk registration failed.";
        }
    }

    // ========================================================
    // 6. VIEWING REGISTERED RISKS
    // ========================================================

    public List<Risk> getAllRisks()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        requirePermission(Permission.VIEW_GRC_RECORDS);

        // ========== OUTPUT ==========

        return riskRepository.findAllRisks();
    }

    // ========================================================
    // 7. CHANGING RISK STATUS SECURELY
    // ========================================================

    public String changeRiskStatus(
            int riskId,
            String newStatus) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity employee;

        String validStatus;
        int rowsUpdated;

        // ========== VALIDATION ==========

        // I obtain the employee making the decision
        // directly from the authenticated session.
        employee = requirePermission(
                Permission.APPROVE_RISK_DECISION
        );

        if (riskId <= 0) {

            return "Invalid risk ID.";
        }

        // ========== INITIALISATION ==========

        validStatus = null;
        rowsUpdated = 0;

        // ========== PROCESSING ==========

        // I only allow statuses supported by BankGuard.
        if (newStatus != null) {

            switch (newStatus.trim().toLowerCase()) {

                case "open" ->
                    validStatus = "Open";

                case "in progress" ->
                    validStatus = "In Progress";

                case "mitigated" ->
                    validStatus = "Mitigated";

                case "closed" ->
                    validStatus = "Closed";

                default ->
                    validStatus = null;
            }
        }

        if (validStatus == null) {

            return "Invalid risk status.";
        }

        // ========== DATABASE PROCESSING ==========

        try {

            // I confirm the acting employee still exists.
            if (!employeeRepository.employeeExists(
                    employee.employeeId())) {

                return "Authenticated employee not found.";
            }

            // I let the existing repository update
            // the risk and save its audit evidence.
            rowsUpdated = riskRepository.updateStatus(
                    riskId,
                    validStatus,
                    employee.employeeId()
            );

            // ========== OUTPUT ==========

            if (rowsUpdated > 0) {

                return "Risk status updated to: "
                        + validStatus
                        + ". Audit record saved.";
            }

            return "No change made. Risk not found "
                    + "or status is already "
                    + validStatus + ".";

        } catch (SQLException | IOException e) {

            return "Risk status update failed.";

        } catch (IllegalArgumentException e) {

            return "Risk status update rejected: "
                    + e.getMessage();
        }
    }

    // ========================================================
    // 8. CHANGING RISK OWNERSHIP SECURELY
    // ========================================================

    public String changeRiskOwner(
            int riskId,
            int newOwnerId) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity employee;
        int rowsUpdated;

        // ========== VALIDATION ==========

        // I require senior risk-decision permission.
        employee = requirePermission(
                Permission.APPROVE_RISK_DECISION
        );

        if (riskId <= 0) {

            return "Invalid risk ID.";
        }

        if (newOwnerId <= 0) {

            return "Invalid new owner ID.";
        }

        // ========== INITIALISATION ==========

        rowsUpdated = 0;

        // ========== DATABASE PROCESSING ==========

        try {

            // I verify the employee receiving ownership.
            if (!employeeRepository.employeeExists(
                    newOwnerId)) {

                return "New risk owner not found. "
                        + "Register the employee first.";
            }

            // I verify the employee making the decision.
            if (!employeeRepository.employeeExists(
                    employee.employeeId())) {

                return "Authenticated employee not found.";
            }

            // I preserve the existing repository's
            // ownership and audit-trail rules.
            rowsUpdated = riskRepository.updateRiskOwner(
                    riskId,
                    newOwnerId,
                    employee.employeeId()
            );

            // ========== OUTPUT ==========

            if (rowsUpdated > 0) {

                return "Risk owner updated successfully! "
                        + "Audit record saved.";
            }

            return "No change made. Risk not found "
                    + "or employee is already the owner.";

        } catch (SQLException | IOException e) {

            return "Risk owner update failed.";

        } catch (IllegalArgumentException e) {

            return "Risk owner update rejected: "
                    + e.getMessage();
        }
    }

    // ========================================================
    // 9. BLOCKING LEGACY STATUS CHANGES
    // ========================================================

    @Deprecated
    public String changeRiskStatus(
            int riskId,
            String newStatus,
            int changedBy) {

        // I reject manually supplied acting employee IDs.
        return "Risk status change rejected: "
                + "authentication required. "
                + "Use the authenticated workflow.";
    }

    // ========================================================
    // 10. BLOCKING LEGACY OWNERSHIP CHANGES
    // ========================================================

    @Deprecated
    public String changeRiskOwner(
            int riskId,
            int newOwnerId,
            int changedBy) {

        // I reject manually supplied acting employee IDs.
        return "Risk ownership change rejected: "
                + "authentication required. "
                + "Use the authenticated workflow.";
    }
}
