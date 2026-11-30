
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED PROJECT TASK SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import com.bankguard.model.ProjectTask;

import com.bankguard.repository.GrcProjectRepository;
import com.bankguard.repository.ProjectTaskRepository;

import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SessionManager;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class ProjectTaskService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final ProjectTaskRepository taskRepository;
    private final GrcProjectRepository projectRepository;
    private final AuthorizationService authorization;
    private final SessionManager sessions;
    private final boolean personalWorkspace;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public ProjectTaskService(SessionManager sessions) {
        this(sessions, false);
    }

    public ProjectTaskService(SessionManager sessions, boolean personalWorkspace) {

        // ========== VALIDATION ==========

        if (sessions == null) {
            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        // ========== INITIALISATION ==========

        taskRepository = new ProjectTaskRepository();
        projectRepository = new GrcProjectRepository();
        authorization = new AuthorizationService(sessions);
        this.sessions = sessions;
        this.personalWorkspace = personalWorkspace;
    }

    @Deprecated
    public ProjectTaskService() {

        // I preserve compilation while blocking
        // unauthenticated use.
        taskRepository = new ProjectTaskRepository();
        projectRepository = new GrcProjectRepository();
        authorization = null;
        sessions = null;
        personalWorkspace = false;
    }

    // ========================================================
    // 3. PERMISSION CHECKS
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
    // 4. CREATING PROJECT TASKS
    // ========================================================

    public String createTask(
            int projectId,
            String taskName,
            String description) {

        // ========== VALIDATION ==========

        requirePermission(Permission.RECORD_ASSESSMENT);

        if (projectId <= 0) {
            return "Invalid project ID.";
        }

        if (taskName == null || taskName.isBlank()) {
            return "Task name is required.";
        }

        if (taskName.trim().length() > 150) {
            return "Task name cannot exceed 150 characters.";
        }

        if (description != null
                && description.trim().length() > 2000) {

            return "Task description cannot exceed 2000 characters.";
        }

        // ========== PROCESSING ==========

        try {

            // I check that the project exists.
            if (!projectRepository.projectExists(projectId, accountId(), !personalWorkspace)) {

                return "Project not found. Create the project first.";
            }

            String validDescription =
                    description == null ? "" : description.trim();

            int rowsInserted = taskRepository.createTask(
                    projectId,
                    taskName.trim(),
                    validDescription
            );

            // ========== OUTPUT ==========

            return rowsInserted > 0
                    ? "Project task created successfully!"
                    : "Project task was not created.";

        } catch (SQLException | IOException e) {

            return "Task creation failed.";
        }
    }

    // ========================================================
    // 5. VIEWING PROJECT TASKS
    // ========================================================

    public List<ProjectTask> getProjectTasks(int projectId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        requirePermission(Permission.VIEW_GRC_RECORDS);

        if (projectId <= 0) {

            throw new IllegalArgumentException(
                    "Project ID must be greater than zero."
            );
        }

        // ========== OUTPUT ==========

        if (!projectRepository.projectExists(projectId, accountId(), !personalWorkspace)) {
            return List.of();
        }
        return taskRepository.findTasksByProject(projectId);
    }

    // ========================================================
    // 6. CHANGING TASK STATUS
    // ========================================================

    public String changeTaskStatus(
            int projectId,
            int taskId,
            String newStatus) {

        // ========== VALIDATION ==========

        requirePermission(Permission.RECORD_ASSESSMENT);

        if (projectId <= 0 || taskId <= 0) {
            return "Invalid project or task ID.";
        }

        // ========== INITIALISATION ==========

        String validStatus = null;

        // ========== PROCESSING ==========

        if (newStatus != null) {

            switch (newStatus.trim().toLowerCase()) {

                case "not started" ->
                    validStatus = "Not Started";

                case "in progress" ->
                    validStatus = "In Progress";

                case "completed" ->
                    validStatus = "Completed";

                default ->
                    validStatus = null;
            }
        }

        if (validStatus == null) {

            return "Invalid task status. Choose Not Started, "
                    + "In Progress or Completed.";
        }

        // ========== DATABASE PROCESSING ==========

        try {

            if (!projectRepository.projectExists(projectId, accountId(), !personalWorkspace)) {
                return "Project not found.";
            }

            int rowsUpdated = taskRepository.updateTaskStatus(
                    projectId,
                    taskId,
                    validStatus
            );

            // ========== OUTPUT ==========

            return rowsUpdated > 0
                    ? "Task status updated to: " + validStatus
                    : "Task not found in the selected project.";

        } catch (SQLException | IOException e) {

            return "Task status update failed.";
        }
    }

    // ========================================================
    // 7. CALCULATING PROJECT PROGRESS
    // ========================================================

    public int getProjectProgress(int projectId)
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        requirePermission(Permission.VIEW_GRC_RECORDS);

        if (projectId <= 0) {

            throw new IllegalArgumentException(
                    "Project ID must be greater than zero."
            );
        }

        if (!projectRepository.projectExists(projectId, accountId(), !personalWorkspace)) {

            throw new IllegalArgumentException(
                    "Project not found."
            );
        }

        // ========== OUTPUT ==========

        return taskRepository.calculateProgress(projectId);
    }
}
