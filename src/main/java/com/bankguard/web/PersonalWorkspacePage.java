package com.bankguard.web;

import com.bankguard.model.GrcProject;
import com.bankguard.repository.ProjectWorkRepository.Work;
import com.bankguard.security.SessionManager;
import com.bankguard.service.GrcProjectService;
import com.bankguard.service.LearningAssignments;
import com.bankguard.service.ProjectTaskService;
import com.bankguard.service.StructuredWorkspace;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import static com.bankguard.web.LocalWebServer.area;
import static com.bankguard.web.LocalWebServer.choice;
import static com.bankguard.web.LocalWebServer.esc;
import static com.bankguard.web.LocalWebServer.input;

final class PersonalWorkspacePage {
    private static final String[] CATEGORIES = {"IT Risk Assessment", "PCI DSS Gap Analysis",
            "Security Control Testing", "Third-Party Risk Assessment", "AI Governance",
            "Business Analysis", "General Technology Risk"};

    private PersonalWorkspacePage() {}

    static String overview(SessionManager session, String username) throws SQLException, IOException {
        var projects = new GrcProjectService(session, true);
        var tasks = new ProjectTaskService(session, true);
        List<GrcProject> all = projects.getAllProjects();
        long completed = all.stream().filter(p -> p.getStatus().equals("Completed")).count();
        int outstanding = 0;
        int total = 0;
        StringBuilder recent = new StringBuilder();
        for (var project : all) {
            var items = tasks.getProjectTasks(project.getProjectId());
            total += items.size();
            outstanding += items.stream().filter(task -> !task.getStatus().equals("Completed")).count();
            if (recent.length() < 2500) {
                Work work = projects.getWork(project.getProjectId());
                recent.append("<li><a href='/workspace/projects#project-").append(project.getProjectId())
                        .append("'>").append(esc(project.getProjectName())).append("</a> · ")
                        .append(esc(project.getStatus())).append(" · ")
                        .append(esc(work.updatedAt() == null ? project.getCreatedAt() : work.updatedAt())).append("</li>");
            }
        }
        var structured = new StructuredWorkspace(session).dashboard();
        return "<h1>Welcome, " + esc(username) + "</h1><div class='stat-grid'>"
                + metric("Active projects", all.size() - completed)
                + metric("Completed projects", completed)
                + metric("Outstanding tasks", outstanding)
                + metric("Task progress", total == 0 ? "—" : (100 * (total - outstanding) / total) + "%")
                + "</div><section class='surface project-panel'><h2>Private project activity</h2><div class='stat-grid'>"
                + metric("Open findings",structured.openFindings()) + metric("High risks",structured.highRisks())
                + metric("Evidence requests",structured.evidenceRequests()) + metric("Overdue actions",structured.overdue())
                + metric("Pending reviews",structured.pendingReviews()) + metric("Scenarios started",structured.startedScenarios())
                + metric("Submitted stages",structured.submittedStages())
                + "</div></section><section class='surface project-panel'><h2>Continue working</h2>"
                + (recent.isEmpty() ? "<p>Create a project to start recording your work.</p>" : "<ul>" + recent + "</ul>")
                + "<a class='primary' href='/workspace/projects#new-project'>Create project</a></section>";
    }

    static String render(SessionManager session, String csrf, boolean portfolio, String assignmentKey)
            throws SQLException, IOException {
        var projects = new GrcProjectService(session, true);
        var tasks = new ProjectTaskService(session, true);
        var all = projects.getAllProjects();
        StringBuilder page = new StringBuilder(portfolio ? "<h1>My portfolio</h1>" : "<h1>My projects</h1>");
        if (!portfolio) {
            page.append("<section class='surface project-panel' id='new-project'><h2>Create project</h2>")
                    .append(form("project", csrf, 0))
                    .append(input("name", "Project name", "text"))
                    .append(choice("category", "Category", CATEGORIES))
                    .append(area("description", "Project description"))
                    .append(button("Create project")).append("</section>");
        }
        int visible = 0;
        for (var project : all) {
            int id = project.getProjectId();
            var work = projects.getWork(id);
            if (portfolio && (!work.inPortfolio() || !project.getStatus().equals("Completed"))) continue;
            visible++;
            page.append("<section class='surface project-panel' id='project-").append(id).append("'><h2>")
                    .append(esc(project.getProjectName())).append("</h2><p>")
                    .append(esc(project.getCategory())).append(" · ").append(esc(project.getStatus()))
                    .append(" · ").append(tasks.getProjectProgress(id)).append("% of tasks complete</p><p>")
                    .append(esc(project.getDescription())).append("</p><a class='secondary' href='/exports/project.pdf?id=")
                    .append(id).append("'>Download PDF</a>");
            page.append(" <a class='secondary' href='/project?id=").append(id).append("'>Open GRC workspace</a>");
            if (portfolio) {
                page.append("<dl><dt>Skills</dt><dd>").append(esc(work.skills()))
                        .append("</dd><dt>Findings</dt><dd>").append(esc(work.findings()))
                        .append("</dd><dt>Work completed</dt><dd>").append(esc(work.notes()))
                        .append("</dd><dt>Outcome</dt><dd>").append(esc(work.outcome()))
                        .append("</dd><dt>Completed</dt><dd>").append(esc(work.completedAt())).append("</dd></dl>");
            } else {
                appendDetails(page, csrf, project, work);
                appendSharing(page, csrf, id, projects.projectMembers(id));
                page.append("<details><summary>Tasks</summary>");
                for (var task : tasks.getProjectTasks(id)) {
                    page.append(form("task-status", csrf, id))
                            .append("<h3>").append(esc(task.getTaskName())).append("</h3><p>")
                            .append(esc(task.getDescription())).append("</p>")
                            .append(hidden("task", task.getTaskId()))
                            .append(selected("status", "Task status", task.getStatus(),
                                    "Not Started", "In Progress", "Completed"))
                            .append(button("Update task"));
                }
                page.append(form("task", csrf, id)).append(input("name", "Task name", "text"))
                        .append(editArea("description", "Task description", ""))
                        .append(button("Add task")).append("</details>");
                appendAssignment(page, csrf, id, work, assignmentKey);
            }
            page.append("</section>");
        }
        if (visible == 0) page.append(portfolio
                ? "<p>Mark a completed project for inclusion in your portfolio to see it here.</p>"
                : "<p>Your private projects will appear here.</p>");
        if (!portfolio) {
            page.append("<section class='surface project-panel'><h2>Shared with me</h2>");
            var shared = projects.sharedProjects();
            if (shared.isEmpty()) page.append("<p>No projects have been shared with you.</p>");
            for (var project : shared) {
                page.append("<article><h3>").append(esc(project.name())).append("</h3><p>")
                        .append(esc(project.category())).append(" · ").append(esc(project.status()))
                        .append(" · ").append(esc(project.owner())).append("</p><p>")
                        .append(esc(project.description())).append("</p><p>")
                        .append(project.completedTasks()).append(" of ").append(project.totalTasks())
                        .append(" tasks complete</p></article>");
            }
            page.append("</section>");
        }
        return page.toString();
    }

    private static void appendDetails(StringBuilder page, String csrf, GrcProject project, Work work) {
        page.append("<details><summary>Project details</summary>").append(form("project-update", csrf, project.getProjectId()))
                .append("<label class='field'>Project name<input name='name' required maxlength='150' value='")
                .append(esc(project.getProjectName())).append("'></label>")
                .append("<label class='field'>Category<input name='category' required maxlength='100' value='")
                .append(esc(project.getCategory())).append("'></label>")
                .append(selected("status", "Project status", project.getStatus(),
                        "Planned", "In Progress", "Completed", "On Hold"))
                .append(editArea("description", "Description", project.getDescription()))
                .append(editArea("objectives", "Objectives", work.objectives()))
                .append(editArea("notes", "Work notes", work.notes()))
                .append(editArea("findings", "Findings or assessments", work.findings()))
                .append(editArea("evidence", "Evidence references", work.evidence()))
                .append(editArea("recommendations", "Recommendations", work.recommendations()))
                .append(editArea("outcome", "Outcome", work.outcome()))
                .append(editArea("skills", "Skills demonstrated", work.skills()))
                .append("<label><input type='checkbox' name='portfolio' value='yes'")
                .append(work.inPortfolio() ? " checked" : "")
                .append("> Include in my private portfolio when completed</label>")
                .append(button("Save project")).append("</details>");
    }

    private static void appendSharing(StringBuilder page, String csrf, int id, List<String> members) {
        page.append("<details><summary>Share project summary</summary>")
                .append("<p>Share the project title, category, description, status and task totals with a BankGuard account.</p>")
                .append(form("project-share", csrf, id)).append(input("username", "BankGuard username", "text"))
                .append(button("Share summary"));
        for (String username : members) {
            page.append(form("project-unshare", csrf, id)).append(hidden("username", username))
                    .append("<span>").append(esc(username)).append("</span> ")
                    .append(button("Revoke access"));
        }
        page.append("</details>");
    }

    private static void appendAssignment(StringBuilder page, String csrf, int id, Work work, String key) {
        var assignment = LearningAssignments.find(work.assignmentKey().isBlank() ? key : work.assignmentKey());
        page.append("<details").append(key != null ? " open" : "")
                .append("><summary>Guided assignment</summary><ul class='assignment-list'>");
        for (var item : LearningAssignments.ALL) {
            if (!work.assignmentKey().isBlank() && !item.key().equals(work.assignmentKey())) continue;
            page.append("<li><a href='/workspace/projects?assignment=").append(item.key())
                    .append("#project-").append(id).append("'>").append(esc(item.title())).append("</a></li>");
        }
        page.append("</ul><p>Each project uses one guided assignment. Create another project to practise a different case.</p>");
        if (assignment != null) {
            boolean saved = assignment.key().equals(work.assignmentKey());
            var answers = saved ? LearningAssignments.decodeAnswers(work.answers()) : List.<String>of();
            page.append("<h3>").append(esc(assignment.title())).append("</h3><p><strong>Simulated evidence.</strong> ")
                    .append(esc(assignment.scenario())).append("</p>").append(form("assignment", csrf, id))
                    .append(hidden("assignment", assignment.key()));
            for (int i = 0; i < assignment.prompts().size(); i++) {
                var prompt = assignment.prompts().get(i);
                String answer = i < answers.size() ? answers.get(i) : "";
                page.append(editArea("answer" + i, prompt.question(), answer));
                if (saved) page.append("<p class='assignment-feedback'>")
                        .append(esc(LearningAssignments.feedback(prompt, answer))).append("</p>");
            }
            if (saved && work.submittedAt() != null) {
                page.append("<p>Submitted ").append(esc(work.submittedAt())).append(" UTC</p>");
            }
            page.append("<button class='secondary' type='submit'>Save draft</button> ")
                    .append("<button class='primary' name='submit' value='yes'>Submit assignment</button></form>");
        }
        page.append("</details>");
    }

    private static String metric(String label, Object value) {
        return "<div class='stat-card'><span>" + label + "</span><strong class='stat-value'>"
                + value + "</strong></div>";
    }

    private static String form(String action, String csrf, int id) {
        return "<form class='work-form' method='post' action='/actions/" + action + "'>"
                + hidden("csrf", csrf) + (id == 0 ? "" : hidden("project", id));
    }

    private static String hidden(String name, Object value) {
        return "<input type='hidden' name='" + name + "' value='" + esc(value.toString()) + "'>";
    }

    private static String button(String label) {
        return "<button class='primary' type='submit'>" + label + "</button></form>";
    }

    private static String editArea(String name, String label, String value) {
        return "<label class='field'>" + esc(label) + "<textarea name='" + name
                + "' rows='3' maxlength='2500'>" + esc(value) + "</textarea></label>";
    }

    private static String selected(String name, String label, String value, String... options) {
        StringBuilder form = new StringBuilder("<label class='field'>").append(label)
                .append("<select name='").append(name).append("'>");
        for (String option : options) {
            form.append("<option").append(option.equals(value) ? " selected" : "")
                    .append(">").append(esc(option)).append("</option>");
        }
        return form.append("</select></label>").toString();
    }
}
