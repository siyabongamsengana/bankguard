package com.bankguard.web;

import com.bankguard.service.ProjectAssignments;
import java.sql.SQLException;
import java.time.LocalDate;
import static com.bankguard.web.LocalWebServer.esc;

final class ProjectAssignmentPage {
    private ProjectAssignmentPage() {}

    static String render(ProjectAssignments assignments,int project,String csrf,String error) throws SQLException {
        var entries=assignments.assignments(project);
        var html=new StringBuilder("<section class='surface project-panel'><h1>")
                .append(project==0 ? "Assigned remediation" : "Remediation assignments").append("</h1>");
        if (error!=null) html.append("<p role='alert'>").append(esc(error)).append("</p>");
        if (project!=0) {
            html.append("<p><a href='/project?id=").append(project).append("&amp;tab=remediation'>Return to remediation</a></p>")
                    .append(form(project,project,csrf,"Assigned"))
                    .append("<label class='field'>Action record ID<input type='number' min='1' name='record' required></label>")
                    .append("<label class='field'>IT Operations Manager username<input name='assignee' maxlength='50' required></label>")
                    .append(note()).append("<button class='primary'>Assign or reassign</button></form>");
        }
        if (entries.isEmpty()) html.append("<p>No current assignments.</p>");
        for (var entry : entries) {
            boolean overdue=entry.due()!=null && LocalDate.parse(entry.due()).isBefore(LocalDate.now())
                    && !entry.status().equals("Implemented");
            html.append("<article><h2>").append(esc(entry.title())).append("</h2><p>Project ").append(entry.project())
                    .append(" · Action ").append(entry.action()).append(" · ").append(esc(entry.assignee())).append("</p><p>")
                    .append(esc(entry.status())).append(" · Due ").append(esc(entry.due())).append(overdue ? " · Overdue" : "")
                    .append(" · Assigned ").append(esc(entry.assigned())).append("</p>");
            if (!entry.status().equals("Implemented") && (project==0 || overdue)) {
                html.append(form(project,entry.project(),csrf,project==0 ? "Progress" : "Escalated"))
                        .append(hidden("record",entry.action())).append(note()).append("<button class='primary'>")
                        .append(project==0 ? "Record progress" : "Escalate overdue action").append("</button></form>");
            }
            html.append("</article>");
        }
        if (project!=0) {
            html.append("<h2>Action history</h2>");
            for (var event : assignments.history(project)) html.append("<p class='record-narrative'>")
                    .append(esc(event.type())).append(" · Action ").append(event.action()).append(" · ")
                    .append(esc(event.actor())).append(" · ").append(esc(event.assignee())).append(" · ")
                    .append(esc(event.date())).append("</p><p class='record-narrative'>").append(esc(event.note())).append("</p>");
        }
        return html.append("</section>").toString();
    }

    private static String form(int context,int project,String csrf,String operation) {
        return "<form class='register-edit' method='post' action='/project-actions'>"+hidden("context",context)
                +hidden("id",project)+hidden("csrf",csrf)+hidden("operation",operation);
    }
    private static String hidden(String name,Object value) {
        return "<input type='hidden' name='"+name+"' value='"+esc(value.toString())+"'>";
    }
    private static String note() {
        return "<label class='field'>Note<textarea name='note' maxlength='16000' required></textarea></label>";
    }
}
