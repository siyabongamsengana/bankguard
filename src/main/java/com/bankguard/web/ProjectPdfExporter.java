package com.bankguard.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * I export existing BankGuard project records into a branded, printable PDF.
 * The controller must authenticate and authorise the requesting user before
 * invoking this class. All exported facts come from SQLite, not generated text.
 */
public final class ProjectPdfExporter {
    private static final Charset WIN_ANSI = Charset.forName("windows-1252");
    private static final Font TEXT_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
    private static final FontRenderContext FONT_CONTEXT = new FontRenderContext(null, true, true);
    private static final double PAGE_W = 595.28;
    private static final double PAGE_H = 841.89;
    private static final double LEFT = 52;
    private static final double RIGHT = 543;
    private static final String NAVY = "0.122 0.231 0.337";
    private static final String GOLD = "0.741 0.647 0.486";
    private static final String INK = "0.145 0.176 0.200";
    private static final String MUTED = "0.39 0.44 0.48";
    private static final String LIGHT = "0.95 0.96 0.96";

    private ProjectPdfExporter() { }

    public record Task(String name, String description, String status) { }
    public record Project(int id, String name, String description, String category,
                          String status, String createdAt, List<Task> tasks) { }

    public static Project load(Connection db, int projectId) throws SQLException {
        return load(db, projectId, null);
    }

    static Project load(Connection db, int projectId, Integer ownerAccountId) throws SQLException {
        if (projectId < 1) return null;
        String name, description, category, status, createdAt;
        try (PreparedStatement statement = db.prepareStatement(
                "SELECT project_name, description, category, status, created_at " +
                "FROM grc_projects WHERE project_id = ? AND owner_account_id IS ?")) {
            statement.setInt(1, projectId);
            statement.setObject(2, ownerAccountId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                name = result.getString(1);
                description = result.getString(2);
                category = result.getString(3);
                status = result.getString(4);
                createdAt = result.getString(5);
            }
        }
        List<Task> tasks = new ArrayList<>();
        try (PreparedStatement statement = db.prepareStatement(
                "SELECT task_name, description, status FROM grc_project_tasks " +
                "WHERE project_id = ? ORDER BY task_id")) {
            statement.setInt(1, projectId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tasks.add(new Task(result.getString(1), result.getString(2), result.getString(3)));
                }
            }
        }
        return new Project(projectId, name, description, category, status, createdAt,
                           List.copyOf(tasks));
    }

    public static byte[] export(Project project) throws IOException {
        return export(project, "", com.bankguard.repository.ProjectWorkRepository.Work.empty());
    }

    static byte[] export(Project project, String author, com.bankguard.repository.ProjectWorkRepository.Work work)
            throws IOException {
        return export(project, author, work, List.of());
    }

    static byte[] export(Project project, String author, com.bankguard.repository.ProjectWorkRepository.Work work,
                         List<String> structured) throws IOException {
        if (project == null) throw new IllegalArgumentException("Project required");
        PdfDocument pdf = new PdfDocument();
        Canvas c = new Canvas(pdf);
        c.begin();
        c.heading("PROJECT OVERVIEW");
        c.field("PROJECT", project.name());
        c.field("CATEGORY", project.category());
        c.field("STATUS", project.status());
        c.field("CREATED", project.createdAt());
        if (!blank(author)) c.field("AUTHOR", author);
        if (!blank(work.completedAt())) c.field("COMPLETED", work.completedAt());
        c.field("PROJECT REFERENCE", "BG-PROJ-" + String.format(Locale.ROOT, "%04d", project.id()));
        c.space(12);
        c.heading("DESCRIPTION");
        c.paragraph(blank(project.description()) ? "No description has been recorded." : project.description());
        c.space(12);
        c.section("OBJECTIVES", work.objectives());
        c.heading("PROGRESS SUMMARY");
        int completed = 0;
        int inProgress = 0;
        for (Task task : project.tasks()) {
            if ("Completed".equalsIgnoreCase(task.status())) completed++;
            if ("In Progress".equalsIgnoreCase(task.status())) inProgress++;
        }
        int total = project.tasks().size();
        c.paragraph(total + " tasks recorded  |  " + completed + " completed  |  " +
                    inProgress + " in progress  |  " + (total - completed - inProgress) + " remaining");
        c.progress(total == 0 ? 0.0 : (double) completed / total);
        c.space(16);
        c.heading("PROJECT TASKS");
        if (total == 0) c.paragraph("No tasks have been recorded for this project.");
        int index = 0;
        for (Task task : project.tasks()) {
            index++;
            c.task(index, task);
        }
        c.space(14);
        c.section("WORK COMPLETED", work.notes());
        c.section("FINDINGS AND ASSESSMENTS", work.findings());
        c.section("EVIDENCE REFERENCES", work.evidence());
        c.section("RECOMMENDATIONS", work.recommendations());
        c.section("CONCLUSION", work.outcome());
        c.section("SKILLS DEMONSTRATED", work.skills());
        var assignment = com.bankguard.service.LearningAssignments.find(work.assignmentKey());
        if (assignment != null) {
            c.heading("GUIDED LEARNING");
            c.paragraph(assignment.title() + (work.submittedAt() == null ? " (draft)" : " (submitted)"));
            c.paragraph("Fictional scenario and simulated evidence. " + assignment.scenario());
            var answers = com.bankguard.service.LearningAssignments.decodeAnswers(work.answers());
            for (int i = 0; i < answers.size(); i++) {
                c.paragraph(assignment.prompts().get(i).question());
                if (!answers.get(i).isBlank()) c.paragraph(answers.get(i));
            }
        }
        if (!structured.isEmpty()) {
            c.heading("STRUCTURED GRC WORKSPACE");
            for (String section : structured) {
                for (String paragraph : section.split("\\R")) c.paragraph(paragraph);
                c.space(8);
            }
        }
        c.heading("RECORD AND ASSURANCE NOTES");
        c.paragraph("This report reflects project and task information stored in the local BankGuard database at the time of export. It does not independently verify the accuracy of the records.");
        c.paragraph("BankGuard is an AI-assisted educational GRC and Business Analysis platform. Ubuntu Digital Bank and its scenarios are fictional. This document is not a certified compliance assessment or a bank-issued report.");
        c.finish();
        return pdf.bytes();
    }

    private static boolean blank(String text) { return text == null || text.isBlank(); }

    private static final class Canvas {
        private final PdfDocument pdf;
        private StringBuilder out;
        private double y;
        private Canvas(PdfDocument pdf) { this.pdf = pdf; }
        void begin() { nextPage(); }
        void nextPage() {
            if (out != null) pdf.addPage(out.toString());
            out = new StringBuilder();
            rect(0, PAGE_H - 108, PAGE_W, 108, NAVY);
            rect(LEFT, PAGE_H - 110, 55, 3, GOLD);
            out.append("q 70 0 0 70 45 739 cm /Logo Do Q\n");
            text("BANKGUARD", 126, PAGE_H - 54, 22, "F2", "1 1 1");
            text("GOVERNANCE  /  RISK  /  COMPLIANCE", 127, PAGE_H - 76, 8, "F1", GOLD);
            text("PROJECT REPORT", RIGHT - 90, PAGE_H - 54, 9, "F2", "1 1 1");
            y = PAGE_H - 145;
        }
        void finish() { if (out != null) pdf.addPage(out.toString()); }
        void check(double amount) { if (y - amount < 76) nextPage(); }
        void space(double amount) { check(amount); y -= amount; }
        void heading(String title) {
            check(31);
            text(title, LEFT, y, 10, "F2", NAVY);
            line(LEFT, y - 11, RIGHT, y - 11, GOLD, 0.65);
            y -= 29;
        }
        void field(String label, String value) {
            List<String> lines = wrap(clean(value), RIGHT - LEFT - 142);
            check(22 + Math.max(0, lines.size() - 1) * 14);
            text(label, LEFT, y, 8, "F2", MUTED);
            int i = 0;
            for (String s : lines) {
                text(s, LEFT + 142, y - i * 14, 10, "F1", INK);
                i++;
            }
            y -= Math.max(21, lines.size() * 14 + 5);
        }
        void paragraph(String value) {
            for (String s : wrap(clean(value), RIGHT - LEFT)) {
                check(17);
                text(s, LEFT, y, 10, "F1", INK);
                y -= 16;
            }
            y -= 5;
        }
        void section(String title, String body) {
            if (blank(body)) return;
            heading(title);
            paragraph(body);
            space(10);
        }
        void task(int index, Task task) {
            check(45);
            paragraph(index + ". " + task.name() + " | " + task.status());
            if (!blank(task.description())) paragraph(task.description());
            space(5);
        }
        void progress(double fraction) {
            check(20);
            rect(LEFT, y - 5, RIGHT - LEFT, 7, LIGHT);
            rect(LEFT, y - 5, Math.max(0, (RIGHT - LEFT) * Math.min(1, fraction)), 7, GOLD);
            y -= 21;
        }
        void rect(double x,double yy,double w,double h,String fill) {
            out.append(fill).append(" rg ").append(x).append(" ").append(yy).append(" ")
               .append(w).append(" ").append(h).append(" re f\n");
        }
        void line(double x,double yy,double xx,double yyy,String stroke,double width) {
            out.append(stroke).append(" RG ").append(width).append(" w ").append(x).append(" ")
               .append(yy).append(" m ").append(xx).append(" ").append(yyy).append(" l S\n");
        }
        void text(String value, double x, double yy, int size, String font, String fill) {
            out.append("BT ").append(fill).append(" rg /").append(font).append(" ")
               .append(size).append(" Tf 1 0 0 1 ").append(x).append(" ")
               .append(yy).append(" Tm (").append(pdfEscape(clean(value)))
               .append(") Tj ET\n");
        }
    }

    private static String clean(String text) {
        if (text == null) return "—";
        return text.replaceAll("[\\p{Cntrl}]", " ");
    }

    private static String pdfEscape(String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static double width(String text) {
        return TEXT_FONT.getStringBounds(text, FONT_CONTEXT).getWidth();
    }

    private static List<String> wrap(String text, double availableWidth) {
        List<String> lines = new ArrayList<>();
        String current = "";
        double maxWidth = availableWidth * .94;
        for (String word : text.split("\\s+")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (width(candidate) <= maxWidth) {
                current = candidate;
                continue;
            }
            if (!current.isEmpty()) lines.add(current);
            current = "";
            for (int i = 0; i < word.length();) {
                int next = word.offsetByCodePoints(i, 1);
                String unit = word.substring(i, next);
                if (width(current + unit) > maxWidth) {
                    lines.add(current);
                    current = "";
                }
                current += unit;
                i = next;
            }
        }
        if (!current.isEmpty() || lines.isEmpty()) lines.add(current);
        return lines;
    }

    /** Tiny PDF 1.4 writer with Helvetica fonts and an embedded original BankGuard JPEG. */
    private static final class PdfDocument {
        private final List<String> pages = new ArrayList<>();
        void addPage(String content) { pages.add(content); }
        byte[] bytes() throws IOException {
            byte[] logo;
            try (InputStream in = ProjectPdfExporter.class.getClassLoader()
                    .getResourceAsStream("web/bankguard-brand.jpg")) {
                if (in == null) throw new IOException("BankGuard logo not available in resources");
                logo = in.readAllBytes();
            }
            ByteArrayOutputStream file = new ByteArrayOutputStream();
            List<Long> offsets = new ArrayList<>();
            write(file, "%PDF-1.4\n%BankGuard\n");
            int count = pages.size();
            int firstPageObject = 7;
            int objects = firstPageObject - 1 + count * 2;
            offsets.add(0L);
            object(file,offsets,1,"<< /Type /Catalog /Pages 2 0 R >>");
            StringBuilder kids = new StringBuilder("[");
            for(int i=0;i<count;i++) kids.append(firstPageObject+i*2).append(" 0 R ");
            kids.append("]");
            object(file,offsets,2,"<< /Type /Pages /Kids "+kids+" /Count "+count+" >>");
            object(file,offsets,3,"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
            object(file,offsets,4,"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");
            offsets.add((long)file.size());
            write(file,"5 0 obj\n<< /Type /XObject /Subtype /Image /Width 1600 /Height 1600 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length "+logo.length+" >>\nstream\n");
            file.write(logo);write(file,"\nendstream\nendobj\n");
            object(file,offsets,6,"<< /Producer (BankGuard Project Export) /Title (BankGuard GRC Project Report) /CreationDate (D:"+LocalDate.now().toString().replace("-", "")+") >>");
            for(int i=0;i<count;i++) {
                int pageObject = firstPageObject+i*2;
                int contentObject = pageObject+1;
                object(file,offsets,pageObject,"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+PAGE_W+" "+PAGE_H+"] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> /XObject << /Logo 5 0 R >> >> /Contents "+contentObject+" 0 R >>");
                String footer = "BT 0.39 0.44 0.48 rg /F1 8 Tf 1 0 0 1 52 44 Tm (BANKGUARD  |  Educational GRC project  |  "+(i+1)+" / "+count+") Tj ET\n";
                byte[] data = (pages.get(i)+"\n"+footer).getBytes(WIN_ANSI);
                offsets.add((long)file.size());
                write(file,contentObject+" 0 obj\n<< /Length "+data.length+" >>\nstream\n");
                file.write(data);write(file,"endstream\nendobj\n");
            }
            long xref = file.size();
            write(file,"xref\n0 "+(objects+1)+"\n0000000000 65535 f \n");
            for(int i=1;i<=objects;i++)write(file,String.format(Locale.ROOT,"%010d 00000 n \n",offsets.get(i)));
            write(file,"trailer\n<< /Size "+(objects+1)+" /Root 1 0 R /Info 6 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");
            return file.toByteArray();
        }
        private static void object(ByteArrayOutputStream file,List<Long> offsets,int id,String text) throws IOException {
            offsets.add((long)file.size()); write(file,id+" 0 obj\n"+text+"\nendobj\n");
        }
        private static void write(ByteArrayOutputStream file,String value) throws IOException {
            file.write(value.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
