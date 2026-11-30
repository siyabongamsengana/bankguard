package com.bankguard.service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

public final class LearningAssignments {
    private LearningAssignments() {}

    public record Prompt(String question, String check, List<String> terms) {}
    public record Assignment(String key, String title, String scenario, List<Prompt> prompts) {}

    public static final List<Assignment> ALL = List.of(
            new Assignment("risk", "IT risk assessment",
                    "Ubuntu Digital Bank recorded 18 suspicious sign-ins across 20 simulated tests. Two new devices passed the detection rules.",
                    List.of(prompt("Describe the cause, risk event and impact.", "Connect the event to a customer or service impact.", "customer", "service", "loss"),
                            prompt("Score likelihood and impact from 1–5. Explain both ratings.", "Name both scoring factors and show your reasoning.", "likelihood", "impact"),
                            prompt("Recommend a treatment, assign an owner and explain residual risk.", "Identify ownership and the exposure that would remain.", "owner", "residual"))),
            new Assignment("controls", "Security control testing",
                    "A simulated access review shows 37 of 40 accounts had documented approval. Three inherited roles lack reviewer sign-off.",
                    List.of(prompt("Write the control objective and describe your test procedure.", "Describe a procedure and the records it uses.", "sample", "record", "approval"),
                            prompt("Assess whether the control is effective. Cite the simulated evidence.", "Reference the sample and exceptions.", "37", "40", "three"),
                            prompt("Recommend follow-up actions and an owner.", "Assign someone to resolve or verify exceptions.", "owner", "review", "verify"))),
            new Assignment("pci", "PCI DSS gap analysis",
                    "A fictional payment service stores tokenised references. A simulated network inventory shows a legacy support host with access to the cardholder data environment.",
                    List.of(prompt("Define your assessment scope and what evidence supports it.", "Identify the host and relevant payment environment.", "host", "network", "cardholder"),
                            prompt("Document the access or segmentation gap and explain its impact.", "Connect the gap to specific access or data exposure.", "access", "segmentation"),
                            prompt("Recommend remediation and describe verification evidence.", "Identify a retest or configuration record.", "retest", "configuration", "evidence"))),
            new Assignment("supplier", "Third-party risk assessment",
                    "A fictional identity verification supplier reports a four-hour recovery target. Its simulated exercise restored service after seven hours.",
                    List.of(prompt("Identify the dependency and its risk to bank customers.", "Describe how an outage affects onboarding or customers.", "onboarding", "customer", "outage"),
                            prompt("Evaluate the supplier controls against the exercise evidence.", "Compare actual recovery to the stated target.", "four", "seven", "target"),
                            prompt("Propose a treatment, owner and ongoing monitoring.", "Assign accountability and specify a monitoring measure.", "owner", "monitor", "report"))),
            new Assignment("ai", "AI governance",
                    "A fictional fraud team proposes an AI model to prioritise customer alerts. Simulated pilot records show longer review queues for new accounts.",
                    List.of(prompt("Describe the use case, affected people and key risks.", "Address the implications of uneven treatment or delays.", "fairness", "delay", "review"),
                            prompt("Recommend controls for decision oversight and appeals.", "Identify human review or a route to challenge decisions.", "human", "appeal", "review"),
                            prompt("Name accountable roles and specify monitoring evidence.", "Tie ownership to a measurable monitoring signal.", "owner", "metric", "monitor"))),
            new Assignment("ba", "Business analysis",
                    "Ubuntu Digital Bank currently tracks remediation in spreadsheets. A simulated handover shows duplicate findings and unsigned closure records.",
                    List.of(prompt("State the business problem, stakeholders and current process.", "Connect stakeholders to specific process steps.", "stakeholder", "process", "closure"),
                            prompt("Write functional and non-functional requirements and a closure rule.", "Include measurable acceptance criteria and the closure condition.", "closure", "must", "criteria"),
                            prompt("Outline your proposed system design and how you would validate it.", "Link design elements to testing or validation evidence.", "test", "verify", "validation")))
    );

    private static Prompt prompt(String question, String check, String... terms) {
        return new Prompt(question, check, List.of(terms));
    }

    public static Assignment find(String key) {
        return ALL.stream().filter(item -> item.key().equals(key)).findFirst().orElse(null);
    }

    public static String feedback(Prompt prompt, String answer) {
        if (answer.isBlank()) return "Response missing. " + prompt.check();
        String lower = answer.toLowerCase(Locale.ROOT);
        if (answer.length() < 60 || prompt.terms().stream().noneMatch(lower::contains)) {
            return "Develop this response. " + prompt.check();
        }
        return "Response includes a relevant term and at least 60 characters. Check whether your explanation is supported. " + prompt.check();
    }

    public static String encodeAnswers(List<String> answers) {
        var encoder = Base64.getEncoder();
        return String.join(".", answers.stream()
                .map(answer -> encoder.encodeToString(answer.getBytes(StandardCharsets.UTF_8)))
                .toList());
    }

    public static List<String> decodeAnswers(String answers) {
        var decoder = Base64.getDecoder();
        return java.util.Arrays.stream(answers.split("\\.", -1))
                .map(answer -> new String(decoder.decode(answer), StandardCharsets.UTF_8)).toList();
    }
}
