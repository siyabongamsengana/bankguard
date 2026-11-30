package com.bankguard.web;

import com.bankguard.service.ProjectDocuments;
import java.time.LocalDate;
import java.sql.SQLException;

import static com.bankguard.web.LocalWebServer.esc;

final class ProjectDocumentPage {
    private ProjectDocumentPage() {}

    static String render(ProjectDocuments documents,int project,int evidence,String csrf) throws SQLException {
        var html=new StringBuilder("<section class='surface project-panel'><h1>")
                .append(evidence==0 ? "Report snapshots" : "Evidence attachments").append("</h1>");
        if (evidence==0) {
            html.append("<p><a href='/project?id=").append(project).append("&amp;tab=reports'>Return to reports</a></p>")
                    .append("<p>Save a dated copy of the current branded report.</p>")
                    .append(form(project,evidence,csrf,"snapshot")).append("<button class='primary'>Save PDF snapshot</button></form>");
            for (var snapshot : documents.snapshots(project)) {
                html.append("<p><a href='/project-document?id=").append(project).append("&amp;snapshot=").append(snapshot.id())
                        .append("'>Download snapshot ").append(snapshot.id()).append("</a> · ").append(esc(snapshot.date()))
                        .append(" · ").append(snapshot.size()).append(" bytes</p><p class='record-narrative'>SHA-256 ")
                        .append(esc(snapshot.digest())).append("</p>");
            }
        } else {
            html.append("<p><a href='/project?id=").append(project).append("&amp;tab=evidence&amp;record=").append(evidence)
                    .append("'>Return to evidence record</a></p><p>Attach PDF, PNG, JPEG or UTF-8 text, up to 4 MiB per file.</p>")
                    .append("<form class='register-edit' data-evidence-upload>")
                    .append(hidden("id",project)).append(hidden("evidence",evidence)).append(hidden("csrf",csrf))
                    .append("<label class='field'>File<input name='attachment' type='file' accept='.pdf,.png,.jpg,.jpeg,.txt' required></label>")
                    .append("<label class='field'>Expiry date<input name='expiry' type='date'></label>")
                    .append("<button class='primary'>Attach file</button><p role='status' data-upload-status></p></form>");
            for (var file : documents.evidence(project,evidence)) {
                boolean expired=file.expiry()!=null && LocalDate.parse(file.expiry()).isBefore(LocalDate.now());
                html.append("<article><h2>").append(esc(file.name())).append("</h2><p>")
                        .append(esc(file.type())).append(" · ").append(file.size()).append(" bytes · ")
                        .append(esc(file.date())).append(" · ").append(esc(file.verdict()))
                        .append(expired ? " · Expired" : "").append("</p><p class='record-narrative'>SHA-256 ")
                        .append(esc(file.digest())).append("</p>");
                if (file.expiry()!=null) html.append("<p>Expires ").append(esc(file.expiry())).append("</p>");
                html.append("<p><a href='/project-document?id=").append(project).append("&amp;file=").append(file.id())
                        .append("'>Download attachment ").append(file.id()).append("</a></p><details><summary>Record owner assessment</summary>")
                        .append(form(project,evidence,csrf,"review")).append(hidden("file",file.id()))
                        .append("<label class='field'>Outcome<select name='verdict'><option>Accepted</option><option>Rejected</option></select></label>")
                        .append("<label class='field'>Reason<textarea name='reason' maxlength='16000' required></textarea></label>")
                        .append("<button class='primary'>Save assessment</button></form></details>");
                for (var review : documents.reviews(project,file.id())) {
                    html.append("<p class='record-narrative'>").append(esc(review.verdict())).append(" · ")
                            .append(esc(review.username())).append(" · ").append(esc(review.date())).append("</p><p class='record-narrative'>")
                            .append(esc(review.reason())).append("</p>");
                }
                html.append("</article>");
            }
        }
        return html.append("</section>").toString();
    }

    private static String form(int project,int evidence,String csrf,String operation) {
        return "<form class='register-edit' method='post' action='/project-document'>"+hidden("id",project)
                +hidden("evidence",evidence)+hidden("csrf",csrf)+hidden("operation",operation);
    }
    private static String hidden(String name,Object value) {
        return "<input type='hidden' name='"+name+"' value='"+esc(value.toString())+"'>";
    }
}
