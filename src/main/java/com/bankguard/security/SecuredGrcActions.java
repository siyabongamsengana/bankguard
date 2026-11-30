
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURED GRC WORKFLOW ACTIONS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I reuse my existing BankGuard business services.
import com.bankguard.service.RiskService;
import com.bankguard.service.ControlTestService;
import com.bankguard.service.AssessmentReviewService;
import com.bankguard.service.RemediationActionService;
import com.bankguard.service.RemediationVerificationService;
import com.bankguard.service.FindingClosureService;

public final class SecuredGrcActions {

    // ========================================================
    // 1. DECLARATIONS
    // ============================================================

    // I check the employee's authenticated session
    // and permissions before sensitive operations.
    private final AuthorizationService authorization;

    // I reuse the business rules from my existing services.
    private final RiskService riskService;

    private final ControlTestService controlTestService;

    private final AssessmentReviewService reviewService;

    private final RemediationActionService remediationService;

    private final RemediationVerificationService verificationService;

    private final FindingClosureService closureService;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public SecuredGrcActions(SessionManager sessions) {

        // ========== VALIDATION ==========

        // I require the application's session manager.
        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        // I use one session manager across all
        // secured GRC business services.
        authorization = new AuthorizationService(sessions);

        riskService = new RiskService(sessions);

        controlTestService = new ControlTestService(sessions);

        reviewService = new AssessmentReviewService(sessions);

        remediationService =
                new RemediationActionService(sessions);

        verificationService =
                new RemediationVerificationService(sessions);

        closureService = new FindingClosureService(sessions);
    }

    // ========================================================
    // 3. RECORDING A CONTROL ASSESSMENT
    // ========================================================

    public String recordControlAssessment(
            int controlId,
            String testProcedure,
            String assessmentPeriod,
            String testResults,
            String conclusion) {

        // ========== PROCESSING ==========

        // I do not ask for or supply a tester ID.
        // ControlTestService obtains the employee
        // from the active authentication session.
        return controlTestService.registerControlTest(
                controlId,
                testProcedure,
                assessmentPeriod,
                testResults,
                conclusion
        );
    }

    // ========================================================
    // 4. REVIEWING A CONTROL ASSESSMENT
    // ========================================================

    public String reviewAssessment(
            int assessmentId,
            String decision,
            String evidenceAssessment,
            String notes) {

        // ========== PROCESSING ==========

        // AssessmentReviewService checks the session
        // and independent-review permission.
        return reviewService.reviewAssessment(
                assessmentId,
                decision,
                evidenceAssessment,
                notes
        );
    }

    // ========================================================
    // 5. COMPLETING A REMEDIATION ACTION
    // ========================================================

    public String completeRemediation(
            int actionId,
            String evidenceReference) {

        // ========== PROCESSING ==========

        // RemediationActionService obtains the signed-in
        // employee and checks the assigned responsibility.
        return remediationService.completeAction(
                actionId,
                evidenceReference
        );
    }

    // ========================================================
    // 6. INDEPENDENTLY VERIFYING REMEDIATION
    // ========================================================

    public String verifyRemediation(
            int findingId,
            String decision,
            String evidenceAssessment,
            String notes) {

        // ========== PROCESSING ==========

        // I never supply a manually entered reviewer ID.
        return verificationService.verifyFinding(
                findingId,
                decision,
                evidenceAssessment,
                notes
        );
    }

    // ========================================================
    // 7. FORMALLY CLOSING A FINDING
    // ========================================================

    public String closeFinding(
            int findingId,
            String closureNotes) {

        // ========== PROCESSING ==========

        // FindingClosureService identifies the authorised
        // closing employee using the active session.
        return closureService.closeFinding(
                findingId,
                closureNotes
        );
    }

    // ========================================================
    // 8. CHANGING AN IT RISK'S STATUS
    // ========================================================

    public String changeRiskStatus(
            int riskId,
            String newStatus) {

        // ========== PROCESSING ==========

        // RiskService verifies the employee's permission
        // and obtains their authenticated identity.
        return riskService.changeRiskStatus(
                riskId,
                newStatus
        );
    }

    // ========================================================
    // 9. CHANGING AN IT RISK'S OWNER
    // ========================================================

    public String changeRiskOwner(
            int riskId,
            int newOwnerId) {

        // ========== PROCESSING ==========

        // The new owner may be another employee.
        // RiskService identifies the person actually
        // making the ownership decision.
        return riskService.changeRiskOwner(
                riskId,
                newOwnerId
        );
    }
}
