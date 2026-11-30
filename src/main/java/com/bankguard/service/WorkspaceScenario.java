package com.bankguard.service;

import java.util.List;
import java.util.Locale;

public final class WorkspaceScenario {
    private WorkspaceScenario() {}

    public record Stage(String title, String document, String register, String principle, String term) {}

    public static final String KEY = "UDB-PCI-001";
    public static final List<Stage> PCI = List.of(
            new Stage("Scope the payment environment", "UDB-SCP-004 · Architecture memo: the mobile banking application shares a network segment and authentication service with payment processing.", "scope", "Explain how shared services affect the preliminary assessment boundary.", "shared"),
            new Stage("Review segmentation evidence", "UDB-SEG-005 · Test report: 19 of 20 unauthorised connections were blocked. One reached a payment server administrative port.", "evidence", "Explain why one material exception matters even when most tests pass.", "exception"),
            new Stage("Assess exposure", "Security review request · Explain the potential impact and distinguish inherent risk from residual risk.", "risk", "State which assumptions support the risk rating.", "impact"),
            new Stage("Register UDB-PCI-001", "Audit observation · Record insufficient network segmentation and link the test evidence.", "finding", "Connect the observation to evidence and business impact.", "evidence"),
            new Stage("Plan remediation", "UDB-REM-006 · IT investigation: an outdated firewall rule remains. IT proposes removal, a review of similar configurations and tighter change control.", "remediation", "Identify the remediation owner and target date.", "owner"),
            new Stage("Escalate the missed deadline", "UDB-REM-007 · IT update: the deadline passed, the rule remains active and no interim control has been demonstrated.", "decision", "Document unresolved exposure and who needs to act.", "escalat"),
            new Stage("Record the conditional extension", "UDB-GOV-008 · Fictional CRO decision: a conditional 14-day extension requires temporary restrictions, daily monitoring and independent retesting.", "decision", "Distinguish the extension from closure or a compliance conclusion.", "condition"),
            new Stage("Request missing evidence", "IT response · Implementation was reported without supporting evidence. Request proof of temporary restrictions and monitoring.", "evidence", "Explain what would demonstrate operation of the temporary controls, who should provide it and when.", "monitor"),
            new Stage("Document follow-up testing", "Independent retest handover · Supporting evidence has still not been supplied. Document what can be tested and what must remain inconclusive.", "assessment", "Explain which evidence is missing and why closure must wait for independent verification.", "verification")
    );

    public static String feedback(Stage stage, String response) {
        boolean addressesTopic = response.toLowerCase(Locale.ROOT).contains(stage.term());
        return (addressesTopic ? "Your response addresses the stage topic. " : "The rubric could not identify the expected topic in your response. ")
                + stage.principle() + " This offline check detects a topic cue and does not validate professional judgement.";
    }
}
