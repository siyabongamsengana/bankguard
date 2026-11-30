
package com.bankguard.ui;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED GRC WORKSPACE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing GRC models.
import com.bankguard.model.Risk;
import com.bankguard.model.Control;
import com.bankguard.model.Finding;

// I reuse my existing GRC business services.
import com.bankguard.service.RiskService;
import com.bankguard.service.ControlService;
import com.bankguard.service.EvidenceService;
import com.bankguard.service.FindingService;
import com.bankguard.service.RemediationActionService;

// I use my authenticated security services.
import com.bankguard.security.SessionManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SecuredGrcActions;

// I use console input and handle database errors.
import java.util.Scanner;
import java.io.IOException;
import java.sql.SQLException;

public final class SecuredGrcWorkspaceMenu {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I reuse the application's input reader.
    private final Scanner input;

    // I verify permissions for the current employee.
    private final AuthorizationService authorization;

    // I use protected operations for sensitive GRC work.
    private final SecuredGrcActions securedActions;

    // I manage risks through the session-aware service.
    private final RiskService riskService;

    // I reuse the other GRC services.
    private final ControlService controlService;

    private final EvidenceService evidenceService;

    private final FindingService findingService;

    // I use a session-aware remediation service.
    private final RemediationActionService remediationService;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public SecuredGrcWorkspaceMenu(
            Scanner input,
            SessionManager sessions) {

        // ========== VALIDATION ==========

        if (input == null || sessions == null) {

            throw new IllegalArgumentException(
                    "Input and session manager are required."
            );
        }

        // ========== INITIALISATION ==========

        this.input = input;

        // I share the existing authenticated session
        // with the workspace and protected services.
        authorization = new AuthorizationService(sessions);

        securedActions = new SecuredGrcActions(sessions);

        riskService = new RiskService(sessions);

        controlService = new ControlService();

        evidenceService = new EvidenceService();

        findingService = new FindingService();

        remediationService =
                new RemediationActionService(sessions);
    }

    // ========================================================
    // 3. STARTING THE GRC WORKSPACE
    // ========================================================

    public void start() {

        // ========== DECLARATIONS ==========

        boolean running;
        String choice;

        // ========== INITIALISATION ==========

        running = true;

        // ========== PROCESSING ==========

        while (running) {

            // I stop the workspace if the employee
            // loses their session or read permission.
            if (!authorization.hasPermission(
                    Permission.VIEW_GRC_RECORDS)) {

                System.out.println(
                        "Your session is invalid or access "
                        + "to the GRC workspace is denied."
                );

                return;
            }

            // I display the available workspace options.
            displayMenu();

            // ========== INPUT ==========

            choice = readText("Choose an option: ");

            // ========== PROCESSING ==========

            try {

                switch (choice) {

                    case "1" -> viewRisks();

                    case "2" -> registerRisk();

                    case "3" -> viewControls();

                    case "4" -> registerControl();

                    case "5" -> recordControlAssessment();

                    case "6" -> registerEvidence();

                    case "7" -> viewFindings();

                    case "8" -> registerFinding();

                    case "9" -> registerRemediation();

                    case "10" -> completeRemediation();

                    case "11" -> changeRiskStatus();

                    case "12" -> changeRiskOwner();

                    case "13" -> running = false;

                    default -> System.out.println(
                            "Invalid menu option."
                    );
                }

            } catch (SecurityException e) {

                // I reject employees who lack permission.
                System.out.println(
                        "Access denied: " + e.getMessage()
                );

            } catch (SQLException | IOException e) {

                // I avoid displaying sensitive
                // database error details.
                System.out.println(
                        "Unable to retrieve GRC records."
                );
            }
        }
    }

    // ========================================================
    // 4. DISPLAYING THE GRC WORKSPACE MENU
    // ========================================================

    private void displayMenu() {

        System.out.println();

        System.out.println(
                "========== BANKGUARD GRC WORKSPACE =========="
        );

        System.out.println("1. View IT risks");

        System.out.println("2. Register an IT risk");

        System.out.println("3. View registered controls");

        System.out.println("4. Register a control");

        System.out.println("5. Record control assessment");

        System.out.println("6. Register assessment evidence");

        System.out.println("7. View findings");

        System.out.println("8. Register a finding");

        System.out.println("9. Register remediation action");

        System.out.println("10. Complete remediation action");

        System.out.println("11. Change risk status");

        System.out.println("12. Change risk owner");

        System.out.println("13. Return to security menu");

        System.out.println(
                "============================================="
        );
    }

    // ========================================================
    // 5. VIEWING REGISTERED IT RISKS
    // ========================================================

    private void viewRisks()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        // I retrieve risks through the authenticated
        // RiskService instead of accessing SQLite directly.
        for (Risk risk : riskService.getAllRisks()) {

            // ========== OUTPUT ==========

            System.out.println();

            System.out.println(
                    "Risk ID: " + risk.getRiskId()
            );

            System.out.println(
                    "Title: " + risk.getTitle()
            );

            System.out.println(
                    "Score: " + risk.getRiskScore()
            );

            System.out.println(
                    "Status: " + risk.getStatus()
            );

            System.out.println(
                    "Owner: " + risk.getOwnerName()
            );
        }
    }

    // ========================================================
    // 6. REGISTERING AN IT RISK
    // ========================================================

    private void registerRisk() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.REGISTER_RISK
        );

        // ========== INPUT ==========

        String title = readText(
                "Risk title: "
        );

        String description = readText(
                "Risk description: "
        );

        int likelihood = readPositiveInt(
                "Likelihood (1-5): "
        );

        int impact = readPositiveInt(
                "Impact (1-5): "
        );

        int ownerId = readPositiveInt(
                "Risk owner employee ID: "
        );

        // ========== PROCESSING ==========

        // I select the person responsible for the risk.
        // The selected owner does not represent the
        // identity of the person using BankGuard.
        String result = riskService.registerRisk(
                title,
                description,
                likelihood,
                impact,
                ownerId
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 7. VIEWING REGISTERED CONTROLS
    // ========================================================

    private void viewControls()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        for (Control control :
                controlService.getAllControls()) {

            // ========== OUTPUT ==========

            System.out.println();

            System.out.println(
                    "Control ID: " + control.getControlId()
            );

            System.out.println(
                    "Control: " + control.getControlName()
            );

            System.out.println(
                    "Risk ID: " + control.getRiskId()
            );

            System.out.println(
                    "Status: " + control.getStatus()
            );
        }
    }

    // ========================================================
    // 8. REGISTERING AN IT CONTROL
    // ========================================================

    private void registerControl() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        // ========== INPUT ==========

        int riskId = readPositiveInt(
                "Linked risk ID: "
        );

        String name = readText(
                "Control name: "
        );

        String objective = readText(
                "Control objective: "
        );

        String type = readText(
                "Control type (Preventive/Detective/Corrective): "
        );

        int ownerId = readPositiveInt(
                "Control owner employee ID: "
        );

        String frequency = readText(
                "Control frequency: "
        );

        // ========== PROCESSING ==========

        // I select an employee to own the control.
        // I do not use this owner ID as proof of login.
        String result = controlService.registerControl(
                riskId,
                name,
                objective,
                type,
                ownerId,
                frequency
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 9. RECORDING A CONTROL ASSESSMENT
    // ========================================================

    private void recordControlAssessment() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        // ========== INPUT ==========

        int controlId = readPositiveInt(
                "Control ID: "
        );

        String procedure = readText(
                "Test procedure: "
        );

        String period = readText(
                "Assessment period: "
        );

        String results = readText(
                "Test results: "
        );

        String conclusion = readText(
                "Conclusion: "
        );

        // ========== PROCESSING ==========

        // I don't ask for a tester ID.
        // The secured service uses the signed-in employee.
        String result =
                securedActions.recordControlAssessment(
                        controlId,
                        procedure,
                        period,
                        results,
                        conclusion
                );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 10. REGISTERING ASSESSMENT EVIDENCE
    // ========================================================

    private void registerEvidence() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.REGISTER_EVIDENCE
        );

        // ========== INPUT ==========

        int testId = readPositiveInt(
                "Control test ID: "
        );

        String name = readText(
                "Evidence name: "
        );

        String source = readText(
                "Evidence source: "
        );

        String description = readText(
                "Evidence description: "
        );

        String reference = readText(
                "Evidence reference: "
        );

        // ========== PROCESSING ==========

        String result = evidenceService.registerEvidence(
                testId,
                name,
                source,
                description,
                reference
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 11. VIEWING REGISTERED FINDINGS
    // ========================================================

    private void viewFindings()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        for (Finding finding :
                findingService.getAllFindings()) {

            // ========== OUTPUT ==========

            System.out.println();

            System.out.println(
                    "Finding ID: " + finding.getFindingId()
            );

            System.out.println(
                    "Title: " + finding.getFindingTitle()
            );

            System.out.println(
                    "Severity: " + finding.getSeverity()
            );

            System.out.println(
                    "Status: " + finding.getStatus()
            );
        }
    }

    // ========================================================
    // 12. REGISTERING A FINDING
    // ========================================================

    private void registerFinding() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        // ========== INPUT ==========

        int testId = readPositiveInt(
                "Assessment test ID: "
        );

        String title = readText(
                "Finding title: "
        );

        String description = readText(
                "Finding description: "
        );

        String severity = readText(
                "Severity: "
        );

        int ownerId = readPositiveInt(
                "Finding owner employee ID: "
        );

        String dueDate = readText(
                "Due date (YYYY-MM-DD): "
        );

        // ========== PROCESSING ==========

        String result = findingService.registerFinding(
                testId,
                title,
                description,
                severity,
                ownerId,
                dueDate
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 13. REGISTERING A REMEDIATION ACTION
    // ========================================================

    private void registerRemediation() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_REMEDIATION
        );

        // ========== INPUT ==========

        int findingId = readPositiveInt(
                "Finding ID: "
        );

        String description = readText(
                "Corrective action: "
        );

        int assignedTo = readPositiveInt(
                "Assign to employee ID: "
        );

        String dueDate = readText(
                "Due date (YYYY-MM-DD): "
        );

        // ========== PROCESSING ==========

        // I use the authenticated remediation service.
        // The assigned employee is the person who will
        // be responsible for completing the corrective work.
        String result = remediationService.registerAction(
                findingId,
                description,
                assignedTo,
                dueDate
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 14. COMPLETING REMEDIATION
    // ========================================================

    private void completeRemediation() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_REMEDIATION
        );

        // ========== INPUT ==========

        int actionId = readPositiveInt(
                "Remediation action ID: "
        );

        String evidenceReference = readText(
                "Completion evidence reference: "
        );

        // ========== PROCESSING ==========

        // I obtain the acting employee from the session
        // instead of asking for their employee ID.
        String result = securedActions.completeRemediation(
                actionId,
                evidenceReference
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 15. CHANGING AN IT RISK'S STATUS
    // ========================================================

    private void changeRiskStatus() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.APPROVE_RISK_DECISION
        );

        // ========== INPUT ==========

        int riskId = readPositiveInt(
                "Risk ID: "
        );

        String status = readText(
                "New risk status: "
        );

        // ========== PROCESSING ==========

        // I use the session-aware risk service.
        // The signed-in employee is recorded as the actor.
        String result = securedActions.changeRiskStatus(
                riskId,
                status
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 16. CHANGING AN IT RISK'S OWNER
    // ========================================================

    private void changeRiskOwner() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.APPROVE_RISK_DECISION
        );

        // ========== INPUT ==========

        int riskId = readPositiveInt(
                "Risk ID: "
        );

        int newOwnerId = readPositiveInt(
                "New risk owner employee ID: "
        );

        // ========== PROCESSING ==========

        // I allow the authorised employee to select
        // a different person as the risk owner.
        //
        // The acting employee is obtained from the session.
        String result = securedActions.changeRiskOwner(
                riskId,
                newOwnerId
        );

        // ========== OUTPUT ==========

        System.out.println(result);
    }

    // ========================================================
    // 17. READING TEXT INPUT
    // ========================================================

    private String readText(String message) {

        // ========== INPUT ==========

        System.out.print(message);

        // ========== OUTPUT ==========

        return input.nextLine().trim();
    }

    // ========================================================
    // 18. READING POSITIVE NUMBERS
    // ========================================================

    private int readPositiveInt(String message) {

        // ========== DECLARATIONS ==========

        String value;
        int number;

        // ========== INPUT ==========

        value = readText(message);

        // ========== VALIDATION ==========

        try {

            number = Integer.parseInt(value);

            if (number <= 0) {

                System.out.println(
                        "Enter a number greater than zero."
                );

                return -1;
            }

        } catch (NumberFormatException e) {

            System.out.println(
                    "Please enter a valid positive number."
            );

            return -1;
        }

        // ========== OUTPUT ==========

        return number;
    }
}
