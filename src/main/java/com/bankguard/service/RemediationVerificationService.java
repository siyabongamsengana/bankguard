
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED REMEDIATION VERIFICATION SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing verification model and repository.
import com.bankguard.model.RemediationVerification;
import com.bankguard.repository.RemediationVerificationRepository;

// I use authenticated identity and permissions.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

// I handle database errors and verification history.
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class RemediationVerificationService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use my repository to save and retrieve
    // independent remediation verification records.
    private final RemediationVerificationRepository
            verificationRepository;

    // I check whether the signed-in employee
    // has permission to verify remediation.
    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public RemediationVerificationService(
            SessionManager sessions) {

        // ========== VALIDATION ==========

        // I require the actual application session
        // before allowing remediation verification.
        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        verificationRepository =
                new RemediationVerificationRepository();

        authorization = new AuthorizationService(sessions);
    }

    // ========================================================
    // 3. TEMPORARY LEGACY CONSTRUCTOR
    // ========================================================

    @Deprecated
    public RemediationVerificationService() {

        // I retain this constructor while older
        // BankGuard classes are being migrated.
        // It cannot authorise verification decisions.
        verificationRepository =
                new RemediationVerificationRepository();

        authorization = null;
    }

    // ========================================================
    // 4. VERIFYING REMEDIATION SECURELY
    // ========================================================

    public String verifyFinding(
            int findingId,
            String decision,
            String evidenceAssessment,
            String notes) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity reviewer;
        String validDecision;
        int rowsInserted;

        // ========== VALIDATION ==========

        // I reject verification without an
        // authenticated security context.
        if (authorization == null) {

            return "Verification rejected: "
                    + "authentication required.";
        }

        // I check whether the signed-in employee
        // has independent-verification permission.
        reviewer = authorization.requirePermission(
                Permission.VERIFY_REMEDIATION
        );

        // I require a valid finding ID.
        if (findingId <= 0) {

            return "Invalid finding ID.";
        }

        // ========== INITIALISATION ==========

        validDecision = null;
        rowsInserted = 0;

        // ========== PROCESSING ==========

        // I only accept decisions supported by BankGuard.
        if (decision != null) {

            switch (decision.trim().toLowerCase()) {

                case "verified" ->
                    validDecision = "Verified";

                case "rejected" ->
                    validDecision = "Rejected";

                default ->
                    validDecision = null;
            }
        }

        // ========== VALIDATION ==========

        if (validDecision == null) {

            return "Invalid decision. "
                    + "Choose Verified or Rejected.";
        }

        // I require a written assessment of the evidence.
        if (evidenceAssessment == null
                || evidenceAssessment.isBlank()) {

            return "Evidence assessment is required.";
        }

        // I require written verification notes.
        if (notes == null || notes.isBlank()) {

            return "Verification notes are required.";
        }

        // I limit the length of written records.
        if (evidenceAssessment.trim().length() > 3000) {

            return "Evidence assessment is too long.";
        }

        if (notes.trim().length() > 3000) {

            return "Verification notes are too long.";
        }

        // ========== DATABASE PROCESSING ==========

        try {

            // I obtain the reviewer ID from the
            // authenticated employee session.
            //
            // My existing repository still checks:
            // 1. The finding exists and is not closed.
            // 2. The reviewer is a registered employee.
            // 3. The reviewer is not the finding owner.
            // 4. The reviewer did not perform remediation.
            // 5. Corrective actions have been completed.
            // 6. Duplicate successful verification is blocked.

            rowsInserted =
                    verificationRepository.registerVerification(
                            findingId,
                            reviewer.employeeId(),
                            validDecision,
                            evidenceAssessment.trim(),
                            notes.trim()
                    );

            // ========== OUTPUT ==========

            if (rowsInserted == 1) {

                return "Remediation verification recorded "
                        + "successfully! Decision: "
                        + validDecision
                        + ". Finding closure is a separate step.";
            }

            return "Remediation verification was not saved.";

        } catch (IllegalArgumentException e) {

            // I explain why the verification
            // was rejected by the business rules.
            return "Verification rejected: "
                    + e.getMessage();

        } catch (SQLException | IOException e) {

            // I avoid exposing database details
            // to an employee using the application.
            return "Remediation verification failed.";
        }
    }

    // ========================================================
    // 5. BLOCKING MANUALLY SUPPLIED REVIEWER IDS
    // ========================================================

    @Deprecated
    public String verifyFinding(
            int findingId,
            int reviewerId,
            String decision,
            String evidenceAssessment,
            String notes) {

        // I reject the old method because a caller
        // could supply another employee's ID.
        //
        // I keep this method temporarily so older
        // BankGuard classes can still compile.

        return "Verification rejected: "
                + "authentication required. "
                + "Use the authenticated workflow.";
    }

    // ========================================================
    // 6. RETRIEVING VERIFICATION HISTORY
    // ========================================================

    public List<RemediationVerification>
            getVerificationHistory(int findingId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        // I require an authenticated security context.
        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        // I require permission to view GRC records.
        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // I reject invalid finding identifiers.
        if (findingId <= 0) {

            throw new IllegalArgumentException(
                    "Finding ID must be greater than zero."
            );
        }

        // ========== PROCESSING ==========

        // I retrieve the verification history
        // linked to the selected finding.
        return verificationRepository
                .findVerificationsByFinding(findingId);
    }
}
