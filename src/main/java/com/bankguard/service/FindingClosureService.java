
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED FINDING CLOSURE SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use the existing finding closure repository.
import com.bankguard.repository.FindingClosureRepository;

// I use authenticated identity and access control.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

import java.io.IOException;
import java.sql.SQLException;

public class FindingClosureService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final FindingClosureRepository closureRepository;

    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public FindingClosureService(
            SessionManager sessions) {

        // ========== VALIDATION ==========

        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        closureRepository = new FindingClosureRepository();

        authorization = new AuthorizationService(sessions);
    }

    // ========================================================
    // 3. TEMPORARY LEGACY CONSTRUCTOR
    // ========================================================

    @Deprecated
    public FindingClosureService() {

        // I retain this constructor during migration,
        // but it cannot authorise finding closure.
        closureRepository = new FindingClosureRepository();

        authorization = null;
    }

    // ========================================================
    // 4. CLOSING A VERIFIED FINDING SECURELY
    // ========================================================

    public String closeFinding(
            int findingId,
            String closureNotes) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity employee;

        int rowsUpdated;

        // ========== VALIDATION ==========

        // I reject closure without an authenticated
        // security context.
        if (authorization == null) {

            return "Finding closure rejected: "
                    + "authentication required.";
        }

        // I require senior closure permission.
        employee = authorization.requirePermission(
                Permission.CLOSE_FINDING
        );

        if (findingId <= 0) {

            return "Invalid finding ID.";
        }

        // I require written justification.
        if (closureNotes == null
                || closureNotes.isBlank()) {

            return "Closure notes are required.";
        }

        if (closureNotes.trim().length() > 3000) {

            return "Closure notes cannot exceed "
                    + "3000 characters.";
        }

        // ========== INITIALISATION ==========

        rowsUpdated = 0;

        // ========== PROCESSING ==========

        try {

            // I use the employee ID obtained from
            // the authenticated session.
            //
            // My existing repository still checks:
            // 1. The finding exists and is open.
            // 2. Corrective actions are complete.
            // 3. Supporting evidence is recorded.
            // 4. Independent verification succeeded.
            // 5. The closure is recorded atomically.

            rowsUpdated = closureRepository.closeFinding(
                    findingId,
                    employee.employeeId(),
                    closureNotes.trim()
            );

            // ========== OUTPUT ==========

            if (rowsUpdated == 1) {

                return "Finding closed successfully! "
                        + "The closure decision and supporting "
                        + "verification have been recorded.";
            }

            return "Finding was not closed.";

        } catch (IllegalArgumentException e) {

            return "Finding closure rejected: "
                    + e.getMessage();

        } catch (SQLException | IOException e) {

            return "Finding closure failed.";
        }
    }

    // ========================================================
    // 5. BLOCKING MANUALLY SUPPLIED CLOSURE IDS
    // ========================================================

    @Deprecated
    public String closeFinding(
            int findingId,
            int closedBy,
            String closureNotes) {

        // I reject the old method because callers
        // could supply another employee's ID.
        return "Finding closure rejected: "
                + "authentication required. "
                + "Use the authenticated workflow.";
    }
}
