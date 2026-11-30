
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - SECURED ASSESSMENT REVIEW SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing assessment review model and repository.
import com.bankguard.model.AssessmentReview;
import com.bankguard.repository.AssessmentReviewRepository;

// I use authenticated sessions and security permissions.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;

// I handle database errors.
import java.io.IOException;
import java.sql.SQLException;

public class AssessmentReviewService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use my existing repository to save review decisions.
    private final AssessmentReviewRepository reviewRepository;

    // I check who is signed in and what they can do.
    private final AuthorizationService authorization;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AssessmentReviewService(
            SessionManager sessions) {

        // ========== VALIDATION ==========

        // I require the actual application session
        // before allowing assessment reviews.
        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        reviewRepository = new AssessmentReviewRepository();

        authorization = new AuthorizationService(
                sessions
        );
    }

    // ========================================================
    // 3. SUPPORTING EXISTING READ-ONLY OPERATIONS
    // ========================================================

    // I retain this constructor temporarily so that
    // older read-only code can still compile.
    // It does not allow the caller to approve anything.
    @Deprecated
    public AssessmentReviewService() {

        reviewRepository = new AssessmentReviewRepository();

        // I do not accept any authenticated identity
        // through this legacy constructor.
        authorization = null;
    }

    // ========================================================
    // 4. REVIEWING AN ASSESSMENT SECURELY
    // ========================================================

    public String reviewAssessment(
            int testId,
            String decision,
            String evidenceAssessment,
            String reviewNotes) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity reviewer;

        String validDecision;

        int rowsInserted;

        // ========== VALIDATION ==========

        // I reject reviews without a session-aware service.
        if (authorization == null) {

            return "Review rejected: authentication required.";
        }

        // I obtain the reviewer from the actual
        // authenticated session.
        reviewer = authorization.requirePermission(
                Permission.REVIEW_ASSESSMENT
        );

        // I require a valid assessment ID.
        if (testId <= 0) {

            return "Invalid assessment ID.";
        }

        // I only allow supported review decisions.
        validDecision = null;

        if (decision != null) {

            switch (decision.trim().toLowerCase()) {

                case "approved" ->
                    validDecision = "Approved";

                case "rejected" ->
                    validDecision = "Rejected";

                default ->
                    validDecision = null;
            }
        }

        if (validDecision == null) {

            return "Invalid decision. "
                    + "Choose Approved or Rejected.";
        }

        // I require a written assessment of the evidence.
        if (evidenceAssessment == null
                || evidenceAssessment.isBlank()) {

            return "Evidence assessment is required.";
        }

        // I require an explanation of the decision.
        if (reviewNotes == null
                || reviewNotes.isBlank()) {

            return "Review notes are required.";
        }

        // I limit the length of written review records.
        if (evidenceAssessment.trim().length() > 3000) {

            return "Evidence assessment is too long.";
        }

        if (reviewNotes.trim().length() > 3000) {

            return "Review notes are too long.";
        }

        // ========== INITIALISATION ==========

        rowsInserted = 0;

        // ========== PROCESSING ==========

        try {

            // I save the review using the employee ID
            // obtained from the authenticated session.
            //
            // My repository still checks whether the
            // reviewer is independent from the tester.
            rowsInserted = reviewRepository.saveReview(
                    testId,
                    reviewer.employeeId(),
                    validDecision,
                    evidenceAssessment.trim(),
                    reviewNotes.trim()
            );

            // ========== OUTPUT ==========

            if (rowsInserted > 0) {

                return "Assessment review recorded "
                        + "successfully! Decision: "
                        + validDecision;
            }

            return "Assessment review was not saved.";

        } catch (IllegalArgumentException e) {

            // I report a business-rule rejection.
            return "Review rejected: " + e.getMessage();

        } catch (SQLException | IOException e) {

            // I avoid exposing internal database details.
            return "Assessment review failed.";
        }
    }

    // ========================================================
    // 5. BLOCKING THE OLD MANUAL REVIEWER ID METHOD
    // ========================================================

    @Deprecated
    public String reviewAssessment(
            int testId,
            int reviewerId,
            String decision,
            String evidenceAssessment,
            String reviewNotes) {

        // I no longer trust a reviewer ID supplied
        // directly by the caller.
        //
        // I keep this signature temporarily so existing
        // Java classes compile while they are migrated.
        //
        // I deliberately do not save the review.
        return "Review rejected: authentication required. "
                + "Use the authenticated review workflow.";
    }

    // ========================================================
    // 6. RETRIEVING AN EXISTING REVIEW
    // ========================================================

    public AssessmentReview getReview(int testId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        if (testId <= 0) {

            throw new IllegalArgumentException(
                    "Assessment ID must be greater than zero."
            );
        }

        // I require a valid session and permission.
        // The legacy constructor cannot grant read access.
        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        return reviewRepository.findReviewByTest(
                testId
        );
    }
}


