package com.bankguard;

import com.bankguard.web.ProjectPdfExporter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import junit.framework.TestCase;

/** Checks PDF export independently of a logged-in browser. */
public class ProjectPdfExporterTest extends TestCase {
    public void testProjectReportHasPdfHeaderAndContent() throws Exception {
        ProjectPdfExporter.Project p = new ProjectPdfExporter.Project(
                3, "Payment Security Assessment", "Fictional GRC exercise",
                "PCI DSS", "In Progress", "2026-11-30",
                List.of(new ProjectPdfExporter.Task("Review evidence", "Check references", "Completed")));
        byte[] bytes = ProjectPdfExporter.export(p);
        String data = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(data.startsWith("%PDF-1.4"));
        assertTrue(data.contains("BANKGUARD"));
        assertTrue(data.contains("Payment Security Assessment"));
        assertTrue(data.contains("Review evidence"));
        assertTrue(data.contains("/Subtype /Image"));
        assertTrue(data.contains("%%EOF"));
    }

    public void testManyTasksCauseMultiplePages() throws Exception {
        List<ProjectPdfExporter.Task> tasks = new ArrayList<>();
        for (int i = 0; i < 55; i++) {
            tasks.add(new ProjectPdfExporter.Task("Task " + i,
                    "Evidence review for the fictional control assessment", "Not Started"));
        }
        byte[] bytes = ProjectPdfExporter.export(new ProjectPdfExporter.Project(
                8, "Long project", "A long description", "Risk", "Open", "2026-11-30", tasks));
        String data = new String(bytes, StandardCharsets.ISO_8859_1);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/Count ([0-9]+)").matcher(data);
        assertTrue(m.find());
        assertTrue(Integer.parseInt(m.group(1)) > 1);
        assertTrue(data.contains("Task 54"));
    }

    public void testUserTextCannotBreakPdfStructure() throws Exception {
        byte[] bytes = ProjectPdfExporter.export(new ProjectPdfExporter.Project(9,
                "Risk (test) \\value", "A harmless ) example", "Risk", "Open", "today", List.of()));
        String data = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(data.startsWith("%PDF-1.4"));
        assertTrue(data.contains("Risk \\(test\\) \\\\value"));
    }
}
