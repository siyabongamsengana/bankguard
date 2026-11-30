package com.bankguard.web;

import com.bankguard.service.ProjectRiskAcceptance;
import java.sql.SQLException;
import static com.bankguard.web.LocalWebServer.esc;

final class ProjectRiskPage {
    private ProjectRiskPage() {}

    static String render(ProjectRiskAcceptance service,int project,String csrf,String error) throws SQLException {
        var requests=service.list(project);
        var html=new StringBuilder("<section class='surface project-panel'><h1>Project risk acceptance</h1>");
        if (error!=null) html.append("<p role='alert'>").append(esc(error)).append("</p>");
        if (project!=0) {
            html.append("<p><a href='/project?id=").append(project).append("&amp;tab=risk'>Return to risks</a></p>")
                    .append("<p>Ask a separate CRO to review a saved residual risk assessment.</p>")
                    .append(form(project,csrf,"request"))
                    .append("<label class='field'>Risk record ID<input type='number' min='1' name='record' required></label>")
                    .append("<label class='field'>CRO username<input name='approver' maxlength='50' required></label>")
                    .append(reason()).append("<button class='primary'>Request acceptance</button></form>");
        }
        if (requests.isEmpty()) html.append("<p>No requests.</p>");
        for (var request : requests) {
            html.append("<article><h2>Risk ").append(request.risk()).append(" · ").append(esc(request.status()))
                    .append("</h2><p>Revision ").append(request.revision()).append(" · ")
                    .append(esc(request.approver())).append(" · ").append(esc(request.requested()))
                    .append("</p><details><summary>Submitted assessment</summary><p class='record-narrative'>")
                    .append(esc(request.packageText())).append("</p><p class='record-narrative'>")
                    .append(esc(request.justification())).append("</p></details>");
            if (!request.outcome().equals("Pending")) {
                html.append("<p class='record-narrative'>").append(esc(request.rationale())).append("</p>");
                if (request.reviewOn()!=null) html.append("<p>Review date ").append(esc(request.reviewOn()))
                        .append("</p><p class='record-narrative'>").append(esc(request.conditions())).append("</p>");
            } else {
                html.append(form(project,csrf,project==0 ? "decide" : "withdraw")).append(hidden("record",request.id()));
                if (project==0) html.append("<label class='field'>Decision<select name='outcome'><option>Declined</option><option>Accepted</option></select></label>")
                        .append("<label class='field'>Conditions for acceptance<textarea name='conditions' maxlength='16000'></textarea></label>")
                        .append("<label class='field'>Review date for acceptance<input name='reviewOn' type='date'></label>");
                html.append(reason()).append("<button class='primary'>")
                        .append(project==0 ? "Submit decision" : "Withdraw request").append("</button></form>");
            }
            html.append("</article>");
        }
        return html.append("</section>").toString();
    }

    private static String form(int project,String csrf,String operation) {
        return "<form class='register-edit' method='post' action='/project-risk-acceptance'>"
                +hidden("id",project)+hidden("csrf",csrf)+hidden("operation",operation);
    }
    private static String hidden(String name,Object value) {
        return "<input type='hidden' name='"+name+"' value='"+esc(value.toString())+"'>";
    }
    private static String reason() {
        return "<label class='field'>Reason<textarea name='reason' maxlength='16000' required></textarea></label>";
    }
}
