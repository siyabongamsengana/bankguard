package com.bankguard.web;

import com.bankguard.service.ProjectReviews;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static com.bankguard.web.LocalWebServer.esc;

final class ProjectReviewPage {
    private ProjectReviewPage() {}

    static void apply(ProjectReviews reviews, Map<String,String> fields, int project) throws SQLException {
        String reason = fields.getOrDefault("reason","");
        int record = StructuredWorkspacePage.number(fields,"record",0);
        switch (fields.getOrDefault("operation","")) {
            case "request" -> reviews.request(project,record,fields.getOrDefault("reviewer","").strip());
            case "withdraw" -> reviews.withdraw(project,record,reason);
            case "close" -> reviews.changeClosure(project,record,true,reason);
            case "reopen" -> reviews.changeClosure(project,record,false,reason);
            case "decide" -> {
                if (project != 0) throw new IllegalArgumentException("Use the review inbox.");
                reviews.decide(record,fields.getOrDefault("outcome",""),reason);
            }
            default -> throw new IllegalArgumentException("Choose a review operation.");
        }
    }

    static String render(ProjectReviews reviews,int project,String csrf,String error,boolean saved) throws SQLException {
        List<ProjectReviews.Review> entries = project == 0 ? reviews.inbox() : reviews.owned(project);
        var html = new StringBuilder("<section class='surface project-panel register-panel'><h1>Independent project reviews</h1>");
        if (project != 0) html.append("<p><a href='/project?id=").append(project).append("'>Return to project</a></p>");
        if (error != null) html.append("<p class='notice' role='alert'>").append(esc(error)).append("</p>");
        if (saved) html.append("<p class='notice notice-ok' role='status'>Review action saved.</p>");
        if (project != 0) {
            html.append("<p>Request an independent review after every linked action is implemented and has collected evidence.</p>")
                .append(form(project,csrf,"request"))
                .append("<label class='field'>Finding record ID<input type='number' min='1' name='record' required></label>")
                .append("<label class='field'>Independent reviewer's username<input name='reviewer' maxlength='50' required></label>")
                .append(button("Request review"))
                .append("<details><summary>Close a verified finding</summary>").append(closure(project,csrf,"close","Close finding"))
                .append("</details><details><summary>Reopen a finding</summary>").append(closure(project,csrf,"reopen","Reopen finding"))
                .append("</details>");
        }
        if (entries.isEmpty()) html.append("<p>No assigned reviews.</p>");
        for (var review : entries) {
            html.append("<article class='project-panel'><h2>Review ").append(review.id())
                    .append(" · ").append(esc(review.outcome())).append("</h2><p>Finding record ")
                    .append(review.finding()).append(" · Reviewer ").append(esc(review.username()))
                    .append(" · Requested ").append(esc(review.requested())).append("</p>")
                    .append("<details><summary>Review package</summary><p class='record-narrative'>")
                    .append(esc(review.contents())).append("</p></details>");
            if (!review.reason().isEmpty()) html.append("<p class='record-narrative'>").append(esc(review.reason())).append("</p>");
            if (review.outcome().equals("Pending")) {
                if (project==0) for (var file : reviews.files(review.id())) {
                    html.append("<p><a href='/review-evidence?review=").append(review.id()).append("&amp;file=").append(file.id())
                            .append("'>Download review attachment: ").append(esc(file.name())).append("</a></p>");
                }
                html.append(form(project,csrf,project == 0 ? "decide" : "withdraw")).append(hidden("record",review.id()));
                if (project == 0) html.append("<label class='field'>Outcome<select name='outcome'><option>Rejected</option><option>Verified</option></select></label>");
                html.append(reason()).append(button(project == 0 ? "Submit review" : "Withdraw request"));
            }
            html.append("</article>");
        }
        return html.append("</section>").toString();
    }

    private static String closure(int project,String csrf,String operation,String label) {
        return form(project,csrf,operation)
                + "<label class='field'>Finding record ID<input type='number' min='1' name='record' required></label>"
                + reason() + button(label);
    }
    private static String form(int project,String csrf,String operation) {
        return "<form class='register-edit' method='post' action='/project-review'>"
                + hidden("id",project) + hidden("csrf",csrf) + hidden("operation",operation);
    }
    private static String hidden(String name,Object value) {
        return "<input type='hidden' name='"+name+"' value='"+esc(value.toString())+"'>";
    }
    private static String reason() {
        return "<label class='field'>Reasoning<textarea name='reason' maxlength='16000' rows='4' required></textarea></label>";
    }
    private static String button(String caption) {
        return "<button class='primary'>"+caption+"</button></form>";
    }
}
