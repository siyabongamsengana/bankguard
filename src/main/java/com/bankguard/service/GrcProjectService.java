
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED GRC PROJECT SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import com.bankguard.model.GrcProject;
import com.bankguard.repository.GrcProjectRepository;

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

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public GrcProjectService(SessionManager sessions) {

        // I require an authenticated session manager.
        if (sessions == null) {
            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        projectRepository = new GrcProjectRepository();
        authorization = new AuthorizationService(sessions);
    }

    // I preserve the old constructor for compilation only.
    // An unauthenticated instance cannot operate on projects.
    @Deprecated
    public GrcProjectService() {

        projectRepository = new GrcProjectRepository();
        authorization = null;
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

        authorization.requirePermission(permission);
    }

    // ========================================================
    // 4. CREATING A GRC PROJECT
    // ========================================================

    public String createProject(
            String projectName,
            String description,
            String category) {

        // ========== VALIDATION ==========

        // I require an authenticated Risk Analyst.
        requirePermission(Permission.REGISTER_RISK);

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

        // ========== PROCESSING ==========

        try {

            int rowsInserted = projectRepository.createProject(
                    projectName.trim(),
                    description.trim(),
                    category.trim()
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

        return projectRepository.findAllProjects();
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

        return projectRepository.projectExists(projectId);
    }
}
