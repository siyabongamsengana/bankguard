package com.bankguard.service;

import java.util.List;
import java.util.Map;
import com.bankguard.service.StructuredWorkspace.Field;

public final class DomainRegisters {
    private DomainRegisters() {}
    public static final List<String> TYPES=List.of("vendor","ai","objective","stakeholder","requirement","change","uat");
    public static final Map<String,String> NAMES=Map.of(
            "vendor","Third parties","ai","AI systems","objective","Business objectives","stakeholder","Stakeholders",
            "requirement","Requirements","change","Change requests","uat","Acceptance tests");
    private static final Map<String,List<Field>> FIELDS=Map.of(
            "vendor", fields("Services|Business owner|Data access and location|Critical dependencies|Due diligence and compliance|Contractual risks|Monitoring and performance|Approval or offboarding record"),
            "ai", fields("Purpose and deployment|System owner|Data sources|Developer or supplier|Privacy assessment|Fairness assessment|Security and accountability|Monitoring plan|Retirement record"),
            "objective", fields("Business problem|Success measures|Current process|Proposed process"),
            "stakeholder",fields("Role|Interests and influence|Elicitation notes|Engagement plan"),
            "requirement",fields("Requirement type|Priority|Elicitation source|Business rule|Acceptance criteria"),
            "change",fields("Requested change|Impact analysis|Implementation decision|Approval reference"),
            "uat",fields("Test procedure|Expected result|Observed result|Decision or sign-off"));
    private static List<Field> fields(String labels) {
        return java.util.Arrays.stream(labels.split("\\|"))
                .map(label -> new Field(label.toLowerCase(java.util.Locale.ROOT).replace(' ','_'),label)).toList();
    }
    public static List<Field> fieldsFor(String type) { return FIELDS.getOrDefault(type,List.of()); }
    public static List<String> statuses(String type) {
        return switch (type) {
            case "vendor" -> List.of("Draft","Due diligence","Approved","Monitoring","Offboarded");
            case "ai" -> List.of("Draft","Assessment","Approved","Monitoring","Retired");
            case "objective","stakeholder" -> List.of("Draft","Active","Superseded");
            case "requirement" -> List.of("Draft","Proposed","Approved","Implemented","Verified","Retired");
            case "change" -> List.of("Draft","Submitted","Approved","Rejected","Implemented");
            case "uat" -> List.of("Draft","Planned","Passed","Failed","Accepted");
            default -> throw new IllegalArgumentException("Unknown register.");
        };
    }
}
