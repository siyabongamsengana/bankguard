package com.bankguard.web;

import com.bankguard.service.ProjectLifecycle;
import java.sql.SQLException;
import static com.bankguard.web.LocalWebServer.esc;

final class ProjectLifecyclePage {
    private ProjectLifecyclePage() {}

    static String render(ProjectLifecycle lifecycle,int project,String csrf,String error) throws SQLException {
        var history=lifecycle.history(project);
        boolean archived=!history.isEmpty() && history.get(0).archived();
        var html=new StringBuilder("<section class='surface project-panel'><h1>Project lifecycle</h1><p><a href='/project?id=")
                .append(project).append("'>Return to project</a></p><p>")
                .append(archived ? "Archived. Records and downloads remain available." : "Active workspace. Archiving preserves records and prevents edits.")
                .append("</p>");
        if (error!=null) html.append("<p role='alert'>").append(esc(error)).append("</p>");
        html.append("<form class='register-edit' method='post' action='/project-lifecycle'>")
                .append("<input type='hidden' name='id' value='").append(project)
                .append("'><input type='hidden' name='csrf' value='").append(esc(csrf))
                .append("'><input type='hidden' name='operation' value='").append(archived ? "restore" : "archive")
                .append("'><label class='field'>Reason<textarea name='reason' maxlength='16000' required></textarea></label>")
                .append("<button class='primary'>").append(archived ? "Restore project" : "Archive project").append("</button></form>");
        for (var event : history) html.append("<p class='record-narrative'>")
                .append(event.archived() ? "Archived" : "Restored").append(" · ").append(esc(event.time()))
                .append(" · ").append(esc(event.reason())).append("</p>");
        return html.append("</section>").toString();
    }
}
