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

    public record Definition(String key, String title, String difficulty, String role, List<Stage> stages) {}
    public static final List<Definition> LIBRARY = List.of(
            new Definition(KEY, "Payment network segmentation", "Intermediate", "Risk Analyst", PCI),
            new Definition("UDB-IT-001-v1", "Account recovery risk", "Beginner", "Risk Analyst", List.of(
                    new Stage("Assess inherent exposure","Service desk memo: agent-assisted recovery was used in 240 fictional cases. Two requests passed triage with incomplete identity checks.","risk","Identify customer impact and justify inherent likelihood and impact.","impact"),
                    new Stage("Evaluate the control","Control design memo: supervisor review is required for high-risk recovery. The sample has one missing approval.","assessment","Explain how the exception affects confidence in the control.","exception"),
                    new Stage("Recommend treatment","Risk committee request: propose a treatment owner and review date. Explain residual uncertainty while the control is retested.","decision","Link the risk and assessment. Explain why residual exposure remains.","residual"))),
            new Definition("UDB-CTL-001-v1", "Access recertification", "Intermediate", "Control Tester", List.of(
                    new Stage("Define the control","Identity team memo: privileged grants should be recertified quarterly by the system owner.","control","Identify population, frequency and the evidence the control should produce.","population"),
                    new Stage("Assess the sample","Fictional test extract: 18 grants were signed on time; one was late and one administrative grant had no approval.","assessment","Explain the materiality of the unsigned privileged grant.","material"),
                    new Stage("Record the exception","Audit handover: preserve both the initial conclusion and a plan to retest after remediation.","finding","Link testing and identify what a retest should demonstrate.","retest"))),
            new Definition("UDB-TPR-001-v1", "Payment supplier assurance", "Intermediate", "Supplier Risk Analyst", List.of(
                    new Stage("Define the dependency","Contract summary: a fictional payment processor handles settlement and relies on one regional provider for failover.","scope","Identify the dependency, parties and affected service boundaries.","dependency"),
                    new Stage("Record assurance evidence","Vendor questionnaire: recovery is asserted within four hours, but the report excludes the current failover provider.","evidence","Describe the assurance gap and what additional evidence is needed.","gap"),
                    new Stage("Assess concentration risk","Procurement memo: no alternative provider can be onboarded this quarter.","risk","Explain concentration, operational impact and a practical treatment proposal.","concentration"))),
            new Definition("UDB-AI-001-v1", "Fraud model monitoring", "Advanced", "AI Governance Analyst", List.of(
                    new Stage("Identify affected parties","Model owner memo: a fictional fraud model prioritises account reviews. A new cohort experiences more delays, and the sample is small.","risk","Describe the potential impact on customers and the limits of the available data.","impact"),
                    new Stage("Assess monitoring","Model monitoring extract: the overall error rate is stable, but cohort-level review and escalation are absent.","assessment","Explain what monitoring and accountability evidence would support oversight.","monitor"),
                    new Stage("Propose oversight conditions","Committee memo: the team must balance fraud losses and customer delays while collecting more evidence.","decision","Assign oversight, human review and a review date. This exercise addresses management-system concepts without asserting ISO certification.","oversight"))),
            new Definition("UDB-BA-001-v1", "Finding closure requirements", "Beginner", "Business Analyst", List.of(
                    new Stage("Map the current process","Operations memo: duplicate findings and unsigned closure notes are common in a fictional spreadsheet workflow.","scope","Identify stakeholders, boundaries and handoffs.","stakeholder"),
                    new Stage("Specify the business rule","Workshop note: the analyst can propose closure, while a separate reviewer verifies implementation evidence.","control","Describe a testable separation-of-duties rule and its expected evidence.","separation"),
                    new Stage("Design acceptance tests","Product owner request: demonstrate a successful closure path and a rejection path for missing verification.","assessment","Connect each acceptance test with a requirement and expected result.","expected")))
    );

    public static Definition definition(String key) {
        return LIBRARY.stream().filter(item -> item.key().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose an available scenario."));
    }

    public static String feedback(Stage stage, String response) {
        boolean addressesTopic = response.toLowerCase(Locale.ROOT).contains(stage.term());
        return (addressesTopic ? "Your response addresses the stage topic. " : "The rubric could not identify the expected topic in your response. ")
                + stage.principle() + " This offline check detects a topic cue and does not validate professional judgement.";
    }
}
