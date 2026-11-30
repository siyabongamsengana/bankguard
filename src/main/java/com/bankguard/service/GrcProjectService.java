
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED GRC PROJECT SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import com.bankguard.model.GrcProject;
import com.bankguard.repository.GrcProjectRepository;
import com.bankguard.repository.ProjectWorkRepository;
import com.bankguard.repository.ProjectSharingRepository;
import com.bankguard.repository.ProjectWorkRepository.Work;

import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SessionManager;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class GrcProjectService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final GrcProjectRepository projectRepository;
    private final AuthorizationService authorization;
    private final SessionManager sessions;
    private final boolean personalWorkspace;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public GrcProjectService(SessionManager sessions) {
        this(sessions, false);
    }

    public GrcProjectService(SessionManager sessions, boolean personalWorkspace) {

        // I require an authenticated session manager.
        if (sessions == null) {
            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        projectRepository = new GrcProjectRepository();
        authorization = new AuthorizationService(sessions);
        this.sessions = sessions;
        this.personalWorkspace = personalWorkspace;
    }

    // I preserve the old constructor for compilation only.
    // An unauthenticated instance cannot operate on projects.
    @Deprecated
    public GrcProjectService() {

        projectRepository = new GrcProjectRepository();
        authorization = null;
        sessions = null;
        personalWorkspace = false;
    }

    // ========================================================
    // 3. ENFORCING AUTHORISATION
    // ========================================================

    private void requirePermission(Permission permission) {

        if (authorization == null) {
            throw new SecurityException(
                    "Authentication required."
            );
        }

        if (!personalWorkspace) {
            authorization.requirePermission(permission);
        }
        accountId();
    }

    private int accountId() {
        SessionManager.Identity identity = sessions == null ? null : sessions.currentIdentity();
        if (identity == null) {
            throw new SecurityException("Authentication required.");
        }
        return identity.accountId();
    }

    // ========================================================
    // 4. CREATING A GRC PROJECT
    // ========================================================

    public String createProject(
            String projectName,
            String description,
            String category) {

        // ========== VALIDATION ==========

        // Console projects keep the legacy role requirement.
        requirePermission(Permission.REGISTER_RISK);

        String error = validateProject(projectName, description, category);
        if (error != null) return error;

        // ========== PROCESSING ==========

        try {

            int rowsInserted = projectRepository.createProject(
                    projectName.trim(),
                    description.trim(),
                    category.trim(),
                    personalWorkspace ? accountId() : null
            );

            // ========== OUTPUT ==========

            return rowsInserted > 0
                    ? "GRC project created successfully!"
                    : "Project was not created.";

        } catch (SQLException | IOException e) {

            return "Project creation failed.";
        }
    }

    // ========================================================
    // 5. VIEWING GRC PROJECTS
    // ========================================================

    public List<GrcProject> getAllProjects()
            throws SQLException, IOException {

        requirePermission(Permission.VIEW_GRC_RECORDS);

        return projectRepository.findAllProjects(accountId(), !personalWorkspace);
    }

    // ========================================================
    // 6. CHECKING PROJECT EXISTENCE
    // ========================================================

    public boolean projectExists(int projectId)
            throws SQLException, IOException {

        requirePermission(Permission.VIEW_GRC_RECORDS);

        if (projectId <= 0) {
            return false;
        }

        return projectRepository.projectExists(projectId, accountId(), !personalWorkspace);
    }
    public Work getWork(int projectId) throws SQLException {
        return new ProjectWorkRepository().find(accountId(), projectId);
    }

    public String updateProject(int projectId, String name, String description, String category,
                                String status, Work work) throws SQLException {
        String error = validateProject(name, description, category);
        if (error != null) return error;
        if (!List.of("Planned", "In Progress", "Completed", "On Hold").contains(status)) {
            return "Choose a valid project status.";
        }
        for (String field : List.of(work.objectives(), work.notes(), work.findings(), work.evidence(),
                work.recommendations(), work.outcome(), work.skills())) {
            if (field.length() > 2500) return "Each project field can contain up to 2500 characters.";
        }
        boolean saved = new ProjectWorkRepository().update(accountId(), projectId, name.trim(),
                category.trim(), description.trim(), status, work);
        return saved ? "Project updated successfully." : "Project not found.";
    }

    public String saveAssignment(int projectId, String key, List<String> answers, boolean submit)
            throws SQLException {
        var assignment = LearningAssignments.find(key);
        if (assignment == null || answers.size() != assignment.prompts().size()) {
            return "Choose a valid guided assignment.";
        }
        if (answers.stream().anyMatch(answer -> answer.length() > 2000)) {
            return "Each answer can contain up to 2000 characters.";
        }
        if (submit && answers.stream().anyMatch(String::isBlank)) {
            return "Answer each prompt before submitting. You can save a draft at any time.";
        }
        boolean saved = new ProjectWorkRepository().saveAssignment(accountId(), projectId, key,
                LearningAssignments.encodeAnswers(answers), submit);
        return saved ? (submit ? "Assignment submitted successfully." : "Assignment draft saved successfully.")
                : "Project not found or already linked to a different guided assignment.";
    }

    public List<ProjectSharingRepository.SharedProject> sharedProjects() throws SQLException {
        return new ProjectSharingRepository().findShared(accountId());
    }

    public List<String> projectMembers(int projectId) throws SQLException {
        return new ProjectSharingRepository().findMembers(accountId(), projectId);
    }

    public String changeSharing(int projectId, String username, boolean share) throws SQLException {
        if (username == null || !username.matches("[A-Za-z][A-Za-z0-9._-]{2,49}")) {
            return "Enter a valid BankGuard username.";
        }
        boolean changed = new ProjectSharingRepository().changeMembership(accountId(), projectId, username, share);
        if (!changed) return "Sharing could not be changed. Check the project and username.";
        return share ? "Project shared successfully." : "Project sharing revoked successfully.";
    }

    private static String validateProject(String projectName, String description, String category) {
        if (projectName == null || projectName.isBlank()) {
            return "Project name is required.";
        }

        if (description == null || description.isBlank()) {
            return "Project description is required.";
        }

        if (category == null || category.isBlank()) {
            return "Project category is required.";
        }

        if (projectName.trim().length() > 150) {
            return "Project name cannot exceed 150 characters.";
        }

        if (description.trim().length() > 2000) {
            return "Project description cannot exceed 2000 characters.";
        }

        if (category.trim().length() > 100) {
            return "Project category cannot exceed 100 characters.";
        }

        return null;
    }
}
