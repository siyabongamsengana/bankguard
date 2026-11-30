package com.bankguard.web;

import com.bankguard.service.StructuredWorkspace;
import com.bankguard.service.WorkspaceScenario;
import java.sql.SQLException;
import static com.bankguard.web.LocalWebServer.esc;

final class LearningDashboardPage {
    private LearningDashboardPage() {}

    static String render(StructuredWorkspace workspace) throws SQLException {
        var html=new StringBuilder("<h1>Learning dashboard</h1><section class='surface project-panel'><h2>Your simulations</h2>");
        var rows=workspace.learningProgress();
        if (rows.isEmpty()) html.append("<p>Create a project to start a fictional banking assignment.</p>");
        else {
            html.append("<div class='table-scroll'><table><thead><tr><th>Project</th><th>Scenario</th><th>Progress</th></tr></thead><tbody>");
            for (var progress : rows) {
                var definition=WorkspaceScenario.definition(progress.scenario());
                html.append("<tr><td><a href='/project?id=").append(progress.project())
                        .append("&amp;tab=simulation'>").append(esc(progress.name())).append("</a></td><td>")
                        .append(esc(definition.title())).append("</td><td>").append(progress.submitted())
                        .append(" of ").append(definition.stages().size()).append(" stages</td></tr>");
            }
            html.append("</tbody></table></div>");
        }
        html.append("<p><a class='primary' href='/workspace/projects#new-project'>Create a learning project</a></p>")
                .append("</section><section class='surface project-panel'><h2>Scenario catalogue</h2><ul>");
        for (var definition : WorkspaceScenario.LIBRARY) {
            html.append("<li>").append(esc(definition.title())).append(" · ")
                    .append(esc(definition.difficulty())).append(" · ").append(definition.stages().size()).append(" stages</li>");
        }
        return html.append("</ul></section>").toString();
    }
}
