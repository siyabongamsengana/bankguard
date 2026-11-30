package com.bankguard.web;

import com.bankguard.service.StructuredWorkspace;
import com.bankguard.service.DomainRegisters;
import com.bankguard.service.StructuredWorkspace.Entry;
import com.bankguard.service.WorkspaceScenario;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static com.bankguard.web.LocalWebServer.esc;

final class StructuredWorkspacePage {
    private static final Map<String,String> NAMES = Map.ofEntries(
            Map.entry("overview","Overview"), Map.entry("scope","Scope"), Map.entry("tasks","Tasks"),
            Map.entry("risk","Risks"), Map.entry("control","Controls"), Map.entry("assessment","Assessments"),
            Map.entry("evidence","Evidence"), Map.entry("finding","Findings"), Map.entry("remediation","Remediation"),
            Map.entry("decision","Reviews and decisions"), Map.entry("reports","Reports"),
            Map.entry("activity","Activity history"), Map.entry("simulation","Guided simulation"));

    private StructuredWorkspacePage() {}

    static String render(StructuredWorkspace workspace, int project, Map<String,String> query, String csrf, String error)
            throws SQLException {
        var info = workspace.overview(project);
        String tab = query.getOrDefault("tab","overview");
        if (!NAMES.containsKey(tab) && !DomainRegisters.NAMES.containsKey(tab) && !tab.equals("trace")) throw new IllegalArgumentException("Choose a workspace section.");
        int page = number(query, "page", 0);
        if (page < 0 || page > 1_000_000) throw new IllegalArgumentException("Invalid page.");
        int offset = page * StructuredWorkspace.PAGE_SIZE;
        String root = "/project?id=" + project;
        var html = new StringBuilder("<header class='page-head'><a href='/workspace/projects'>My projects</a><h1>")
                .append(esc(info.name())).append("</h1><p>BG-PROJ-").append(project).append(" · ")
                .append(esc(info.category())).append(" · ").append(esc(info.status())).append("</p></header>")
                .append("<nav class='register-nav' aria-label='Project sections'>");
        for (String section : List.of("overview","scope","tasks","risk","control","assessment","evidence",
                "finding","remediation","decision","reports","activity","simulation")) {
            html.append("<a href='").append(root).append("&amp;tab=").append(section).append("'")
                    .append(section.equals(tab) ? " aria-current='page'" : "").append(">")
                    .append(NAMES.get(section)).append("</a>");
        }
        html.append("<a href='/project-review?id=").append(project).append("'>Independent reviews</a>");
        for (String domain : DomainRegisters.TYPES) {
            html.append("<a href='").append(root).append("&amp;tab=").append(domain).append("'")
                    .append(domain.equals(tab) ? " aria-current='page'" : "").append(">")
                    .append(DomainRegisters.NAMES.get(domain)).append("</a>");
        }
        html.append("<a href='").append(root).append("&amp;tab=trace'>Traceability</a>");
        html.append("<a href='/project-lifecycle?id=").append(project).append("'>Project lifecycle</a>");
        html.append("</nav><section class='surface project-panel register-panel'><h2>").append(NAMES.getOrDefault(tab,DomainRegisters.NAMES.getOrDefault(tab,"Requirements traceability"))).append("</h2>");
        if (error != null) html.append("<p class='notice' role='alert'>").append(esc(error)).append("</p>");
        else if ("yes".equals(query.get("saved"))) html.append("<p class='notice notice-ok' role='status'>Saved.</p>");
        switch (tab) {
            case "overview" -> html.append("<p>Owner: ").append(esc(info.owner()))
                    .append(" · Created: ").append(esc(info.created())).append("</p><ul><li>Open findings: ")
                    .append(info.openFindings()).append("</li><li>Overdue remediation: ").append(info.overdue())
                    .append("</li><li>High risks: ").append(info.highRisks())
                    .append("</li><li>Outstanding evidence requests: ").append(info.pendingEvidence())
                    .append("</li><li>Structured records: ").append(info.totals().values().stream().mapToInt(Integer::intValue).sum())
                    .append("</li></ul><p>Use the registers to record and link work. Project records are private. Assigned independent reviewers receive only the submitted review package.</p>");
            case "tasks" -> html.append("<p>Use the existing task workspace to create tasks and update progress.</p><a class='secondary' href='/workspace/projects#project-")
                    .append(project).append("'>Open project tasks</a>");
            case "reports" -> html.append("<p>Reports include project details, tasks, structured records, related references and simulation responses.</p>")
                    .append("<a class='secondary' href='/exports/project.pdf?id=").append(project).append("'>Download branded project report</a> <a class='secondary' href='/project-document?id=")
                    .append(project).append("'>Report snapshots</a>");
            case "activity" -> {
                var history = workspace.history(project, offset);
                if (history.isEmpty()) html.append("<p>No revisions recorded on this page.</p>");
                for (var event : history.stream().limit(StructuredWorkspace.PAGE_SIZE).toList()) {
                    html.append("<details><summary>Record ").append(event.record()).append(" · Revision ")
                            .append(event.revision()).append(" · ").append(esc(event.actor())).append(" · ")
                            .append(esc(event.date())).append("</summary><p class='record-narrative'>")
                            .append(esc(event.snapshot())).append("</p></details>");
                }
                pagination(html, root+"&amp;tab=activity",page,history.size());
            }
            case "trace" -> trace(html,workspace,project,root,page,offset);
            case "simulation" -> simulation(html,workspace,project,root,csrf);
            default -> register(html,workspace,project,root,tab,query,csrf,page,offset);
        }
        return html.append("</section>").toString();
    }

    private static void trace(StringBuilder html,StructuredWorkspace workspace,int project,String root,int page,int offset)
            throws SQLException {
        var requirements=workspace.list(project,"requirement","","",offset);
        if (requirements.isEmpty()) { html.append("<p>Add requirements and link objectives, implementation decisions and acceptance tests to build the matrix.</p>"); return; }
        html.append("<div class='table-scroll'><table><thead><tr><th>Requirement</th><th>Objectives</th><th>Implementation</th><th>Acceptance tests</th></tr></thead><tbody>");
        for (Entry requirement : requirements.stream().limit(StructuredWorkspace.PAGE_SIZE).toList()) {
            var detail=workspace.detail(project,requirement.id());
            var related=java.util.stream.Stream.concat(detail.links().stream(),detail.backlinks().stream()).distinct().toList();
            html.append("<tr><td><a href='").append(root).append("&amp;tab=requirement&amp;record=")
                    .append(requirement.id()).append("'>").append(esc(requirement.reference())).append("</a></td>");
            for (var group : List.of(List.of("objective"),List.of("decision","change"),List.of("uat","assessment"))) {
                html.append("<td>");
                boolean found=false;
                for (Entry record : related) {
                    if (!group.contains(record.kind())) continue;
                    html.append("<a href='").append(root).append("&amp;tab=").append(record.kind()).append("&amp;record=")
                            .append(record.id()).append("'>").append(esc(record.reference())).append("</a> ");
                    found=true;
                }
                if (!found) html.append("Unlinked");
                html.append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</tbody></table></div>");
        pagination(html,root+"&amp;tab=trace",page,requirements.size());
    }

    private static void register(StringBuilder html, StructuredWorkspace workspace, int project, String root, String tab,
                                 Map<String,String> query, String csrf, int page, int offset) throws SQLException {
        String path = root + "&amp;tab=" + tab;
        if (tab.equals("risk")) {
            html.append("<p><a class='secondary' href='/project-risk-acceptance?id=").append(project)
                    .append("'>Request or monitor risk acceptance</a></p>");
        }
        if (tab.equals("remediation")) {
            html.append("<p><a class='secondary' href='/project-actions?context=").append(project)
                    .append("'>Assign and track remediation</a></p>");
        }
        int record = number(query,"record",0);
        if (record != 0 || "yes".equals(query.get("new"))) {
            StructuredWorkspace.Detail detail = record == 0 ? null : workspace.detail(project,record);
            if (detail != null && !detail.entry().kind().equals(tab)) throw new IllegalArgumentException("Open the correct register.");
            html.append("<p><a href='").append(path).append("'>Back to register</a></p>");
            if (detail != null && detail.entry().status().equals("Closed")) {
                html.append("<p>Closed · <a href='/project-review?id=").append(project)
                        .append("'>Reopen through Independent reviews</a></p><p class='record-narrative'>")
                        .append(esc(detail.entry().narrative())).append("</p>");
            } else {
                editor(html,project,tab,csrf,detail);
            }
            if (detail != null) {
                if (tab.equals("evidence")) {
                    html.append("<p><a class='secondary' href='/project-document?id=").append(project)
                            .append("&amp;evidence=").append(record).append("'>Evidence attachments</a></p>");
                }
                links(html, root, "Related records", detail.links());
                links(html, root, "Linked from", detail.backlinks());
            }
            return;
        }
        String keyword = query.getOrDefault("q","").strip();
        String status = query.getOrDefault("status","");
        if (keyword.length() > 200) throw new IllegalArgumentException("Search text is too long.");
        var records = workspace.list(project,tab,keyword,status,offset);
        html.append("<form method='get' action='/project' class='register-search'>")
                .append(hidden("id",project)).append(hidden("tab",tab))
                .append(input("q","Search records",keyword,"search",200))
                .append(select("status","Status",status, StructuredWorkspace.statuses(tab),true))
                .append("<button class='secondary'>Filter</button></form><p><a class='primary' href='")
                .append(path).append("&amp;new=yes'>New record</a> <a class='secondary' href='/exports/register.csv?id=")
                .append(project).append("&amp;kind=").append(tab).append("'>Download register CSV</a></p>");
        if (records.isEmpty()) html.append("<p>No matching records.</p>");
        else {
            html.append("<div class='table-scroll'><table><thead><tr><th>ID</th><th>Reference and title</th><th>Status</th><th>Owner</th><th>Due</th></tr></thead><tbody>");
            for (Entry entry : records.stream().limit(StructuredWorkspace.PAGE_SIZE).toList()) {
                boolean overdue = tab.equals("remediation") && entry.due() != null
                        && !entry.status().equals("Implemented") && LocalDate.parse(entry.due()).isBefore(LocalDate.now());
                html.append("<tr><td>").append(entry.id()).append("</td><td><a href='").append(path)
                        .append("&amp;record=").append(entry.id()).append("'>").append(esc(entry.reference())).append(" · ")
                        .append(esc(entry.title())).append("</a></td><td>").append(esc(entry.status()))
                        .append(overdue ? " · Overdue" : "").append("</td><td>")
                        .append(esc(entry.owner())).append("</td><td>").append(esc(entry.due())).append("</td></tr>");
            }
            html.append("</tbody></table></div>");
        }
        pagination(html,path+"&amp;q="+encoded(keyword)+"&amp;status="+encoded(status),page,records.size());
    }

    private static void editor(StringBuilder html, int project, String tab, String csrf, StructuredWorkspace.Detail detail) {
        Entry entry = detail == null ? new Entry(0,tab,"","","","","",null,"Draft",null,
                null,null,null,null,0,null) : detail.entry();
        html.append("<form class='register-edit' method='post' action='/project'>").append(hidden("id",project))
                .append(hidden("tab",tab)).append(hidden("csrf",csrf)).append(hidden("record",entry.id()))
                .append(hidden("revision",entry.revision()));
        if (detail != null) {
            html.append("<p>Record ").append(entry.id()).append(" · Revision ").append(entry.revision())
                    .append(" · ").append(esc(entry.updated())).append("</p><p class='record-narrative'>")
                    .append(esc(entry.narrative())).append("</p>");
        }
        html.append(input("reference","Reference",entry.reference(),"text",80))
                .append(input("title","Title",entry.title(),"text",200))
                .append(select("status","Status",entry.status(),StructuredWorkspace.statuses(tab),false))
                .append(input("owner","Owner or source",entry.owner(),"text",160))
                .append(input("requirement","Framework requirement or reference",entry.requirement(),"text",240))
                .append(input("due","Due date",entry.due(),"date",10));
        if (List.of("risk","finding","vendor","ai").contains(tab)) {
            html.append(select("severity","Severity",entry.severity(),List.of("Low","Medium","High","Critical"),true));
            html.append(score("likelihood","Inherent likelihood",entry.likelihood()))
                    .append(score("impact","Inherent impact",entry.impact()))
                    .append(score("residualLikelihood","Residual likelihood",entry.residualLikelihood()))
                    .append(score("residualImpact","Residual impact",entry.residualImpact()));
            if (entry.inherentScore() != null) html.append("<p>Inherent score: ").append(entry.inherentScore()).append(" / 25</p>");
            if (entry.residualScore() != null) html.append("<p>Residual score: ").append(entry.residualScore()).append(" / 25</p>");
        }
        String guidance = switch (tab) {
            case "finding" -> "Record the observation, expected and actual conditions, root cause, impact and recommended treatment.";
            case "assessment" -> "Describe the period, objective, method, sample, expected and actual results, exceptions and conclusion.";
            case "risk" -> "Describe the business process, asset, exposure, controls, appetite and proposed treatment.";
            case "decision" -> "Record the decision maker, decision, justification, conditions, evidence and review date. This is a record, not an approval.";
            case "evidence" -> "Describe the evidence source and type, date collected, period covered and review notes. Store references only.";
            default -> "Record the relevant details. Paragraph breaks are preserved.";
        };
        html.append("<details><summary>Register-specific details</summary>");
        for (var field : StructuredWorkspace.fields(tab)) {
            String value = detail == null ? "" : detail.fields().getOrDefault(field.key(),"");
            html.append(area("detail_"+field.key(),field.label(),value,4000));
        }
        html.append("</details>");
        html.append("<p>").append(guidance).append("</p>")
                .append(area("narrative","Narrative",entry.narrative(),32000))
                .append(input("related","Related record IDs, separated by commas",detail == null ? "" :
                        String.join(", ",detail.links().stream().map(link -> Integer.toString(link.id())).toList()),"text",1600))
                .append("<button class='primary'>Save record</button></form>");
    }

    private static void simulation(StringBuilder html, StructuredWorkspace workspace, int project, String root, String csrf) throws SQLException {
        var responses = workspace.responses(project);
        var scenario=workspace.scenario(project);
        var attempts=workspace.attempts(project);
        if (!attempts.isEmpty()) {
            html.append("<details><summary>Earlier simulation attempts</summary>");
            for (var stage : attempts) html.append("<details><summary>Attempt ").append(stage.attempt())
                    .append(" · ").append(esc(stage.scenario())).append(" · Stage ").append(stage.stage()+1)
                    .append("</summary><p class='record-narrative'>").append(esc(stage.response()))
                    .append("</p><p class='record-narrative'>").append(esc(stage.feedback()))
                    .append("</p><p class='record-narrative'>").append(esc(stage.snapshot())).append("</p></details>");
            html.append("</details>");
        }

        if (responses.isEmpty()) {
            html.append("<h3>Simulation library</h3><form class='register-edit' method='post' action='/project?choose=yes'>")
                    .append(hidden("id",project)).append(hidden("tab","simulation")).append(hidden("csrf",csrf))
                    .append("<label class='field'>Scenario<select name='scenario'>");
            for (var item : WorkspaceScenario.LIBRARY) {
                html.append("<option value='").append(esc(item.key())).append("'")
                        .append(item.key().equals(scenario.key()) ? " selected" : "").append(">")
                        .append(esc(item.title())).append(" · ").append(esc(item.difficulty())).append("</option>");
            }
            html.append("</select></label><button class='secondary'>Choose scenario</button></form>");
        }
        html.append("<h3>").append(esc(scenario.title())).append("</h3><p>Fictional Ubuntu Digital Bank · ")
                .append(esc(scenario.role())).append(" · ").append(esc(scenario.difficulty())).append("</p>")
                .append("<p>Save the requested register record, then submit your reasoning. After the first stage, use a new project to try a different scenario.</p><p>")
                .append(responses.size()).append(" of ").append(scenario.stages().size()).append(" stages saved.</p>");
        for (var response : responses) {
            var stage = scenario.stages().get(response.stage());
            html.append("<details><summary>").append(esc(stage.title())).append("</summary><p>")
                    .append(esc(stage.document())).append("</p><p class='record-narrative'>")
                    .append(esc(response.text())).append("</p><p>").append(esc(response.feedback()))
                    .append("</p><p><a href='").append(root).append("&amp;tab=").append(stage.register())
                    .append("&amp;record=").append(response.record()).append("'>Open saved record</a></p></details>");
        }
        if (responses.size() == scenario.stages().size()) {
            html.append("<p>Exercise complete. Use Reports to export your work and Independent reviews to manage eligible findings.</p>")
                    .append("<form method='post' action='/project?reattempt=yes'>").append(hidden("id",project))
                    .append(hidden("tab","simulation")).append(hidden("csrf",csrf)).append(hidden("reattempt","yes"))
                    .append("<p>Starting again preserves this attempt and its record snapshots.</p><button class='secondary'>Start another attempt</button></form>");
            return;
        }
        var stage = scenario.stages().get(responses.size());
        if (!attempts.isEmpty() && scenario.key().equals(WorkspaceScenario.KEY) && responses.size()==3) {
            html.append("<p>For a new finding in this reattempt, use UDB-PCI-001-R followed by a number.</p>");
        }
        html.append("<h3>").append(esc(stage.title())).append("</h3><p class='notice'>Fictional document · ")
                .append(esc(stage.document())).append("</p><p>").append(esc(stage.principle()))
                .append("</p><p><a href='").append(root).append("&amp;tab=").append(stage.register())
                .append("'>Open ").append(NAMES.get(stage.register())).append(" register</a></p>")
                .append("<form class='register-edit' method='post' action='/project'>")
                .append(hidden("id",project)).append(hidden("tab","simulation")).append(hidden("csrf",csrf))
                .append(hidden("stage",responses.size())).append(input("record","Saved record ID","","number",10))
                .append(area("response","Decision and reasoning","",16000))
                .append("<button class='primary'>Submit stage</button></form>");
    }

    private static void links(StringBuilder html,String root,String label,List<Entry> links) {
        if (links.isEmpty()) return;
        html.append("<h3>").append(label).append("</h3><ul>");
        for (Entry link : links) html.append("<li><a href='").append(root).append("&amp;tab=")
                .append(link.kind()).append("&amp;record=").append(link.id()).append("'>")
                .append(esc(link.reference())).append(" · ").append(esc(link.title())).append("</a></li>");
        html.append("</ul>");
    }

    private static void pagination(StringBuilder html,String path,int page,int size) {
        if (page > 0) html.append("<a class='secondary' href='").append(path).append("&amp;page=").append(page-1).append("'>Previous page</a> ");
        if (size > StructuredWorkspace.PAGE_SIZE) html.append("<a class='secondary' href='").append(path).append("&amp;page=").append(page+1).append("'>Next page</a>");
    }

    static Entry readEntry(Map<String,String> form) {
        return new Entry(number(form,"record",0),form.getOrDefault("tab",""),value(form,"reference"),
                value(form,"title"),value(form,"narrative"),value(form,"owner"),value(form,"requirement"),
                nullable(form,"due"),value(form,"status"),nullable(form,"severity"),integer(form,"likelihood"),
                integer(form,"impact"),integer(form,"residualLikelihood"),integer(form,"residualImpact"),
                number(form,"revision",0),null);
    }

    static Map<String,String> readDetails(Map<String,String> form, String kind) {
        Map<String,String> details = new LinkedHashMap<>();
        for (var field : StructuredWorkspace.fields(kind)) {
            details.put(field.key(),value(form,"detail_"+field.key()));
        }
        return details;
    }

    static List<Integer> readLinks(Map<String,String> form) {
        String links = value(form,"related");
        return links.isEmpty() ? List.of() : Arrays.stream(links.split(",",-1))
                .map(String::strip).map(Integer::parseInt).toList();
    }

    static int number(Map<String,String> query,String key,int fallback) {
        return Integer.parseInt(query.getOrDefault(key,Integer.toString(fallback)));
    }

    private static Integer integer(Map<String,String> query,String key) {
        String value = nullable(query,key);
        return value == null ? null : Integer.valueOf(value);
    }
    private static String value(Map<String,String> fields,String key) { return fields.getOrDefault(key,"").strip(); }
    private static String nullable(Map<String,String> fields,String key) {
        String value = value(fields,key);
        return value.isEmpty() ? null : value;
    }
    private static String encoded(String text) { return URLEncoder.encode(text,StandardCharsets.UTF_8); }
    private static String hidden(String name,Object value) {
        return "<input type='hidden' name='"+name+"' value='"+esc(value.toString())+"'>";
    }
    private static String input(String name,String label,String value,String type,int length) {
        return "<label class='field'>"+label+"<input name='"+name+"' type='"+type+"' value='"+esc(value)
                +"' maxlength='"+length+"'></label>";
    }
    private static String area(String name,String label,String value,int length) {
        return "<label class='field'>"+label+"<textarea name='"+name+"' rows='10' maxlength='"+length+"'>"
                +esc(value)+"</textarea></label>";
    }
    private static String score(String name,String label,Integer value) {
        return select(name,label,value == null ? null : value.toString(),List.of("1","2","3","4","5"),true);
    }
    private static String select(String name,String label,String selected,List<String> options,boolean blank) {
        var html = new StringBuilder("<label class='field'>").append(label).append("<select name='").append(name).append("'>");
        if (blank) html.append("<option value=''>Any or unset</option>");
        for (String item : options) html.append("<option").append(item.equals(selected) ? " selected" : "")
                .append(">").append(esc(item)).append("</option>");
        return html.append("</select></label>").toString();
    }
}
