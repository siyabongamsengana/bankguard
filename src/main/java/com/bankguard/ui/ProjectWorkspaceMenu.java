
package com.bankguard.ui;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED PROJECT WORKSPACE MENU
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import com.bankguard.model.GrcProject;
import com.bankguard.model.ProjectTask;

import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SessionManager;

import com.bankguard.service.GrcProjectService;
import com.bankguard.service.ProjectTaskService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

public final class ProjectWorkspaceMenu {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final Scanner input;
    private final AuthorizationService authorization;
    private final GrcProjectService projectService;
    private final ProjectTaskService taskService;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public ProjectWorkspaceMenu(
            Scanner input,
            SessionManager sessions) {

        // ========== VALIDATION ==========

        if (input == null || sessions == null) {

            throw new IllegalArgumentException(
                    "Input and session manager are required."
            );
        }

        // ========== INITIALISATION ==========

        this.input = input;

        authorization = new AuthorizationService(sessions);

        projectService = new GrcProjectService(sessions);

        taskService = new ProjectTaskService(sessions);
    }

    // I block the old menu constructor,
    // which had no authenticated session.
    @Deprecated
    public ProjectWorkspaceMenu(Scanner input) {

        if (input == null) {

            throw new IllegalArgumentException(
                    "Input reader is required."
            );
        }

        this.input = input;
        authorization = null;
        projectService = null;
        taskService = null;
    }

    // ========================================================
    // 3. STARTING THE WORKSPACE
    // ========================================================

    public void start() {

        // ========== VALIDATION ==========

        if (authorization == null) {

            throw new SecurityException(
                    "Authentication required."
            );
        }

        // ========== INITIALISATION ==========

        boolean running = true;

        // ========== PROCESSING ==========

        while (running) {

            authorization.requirePermission(
                    Permission.VIEW_GRC_RECORDS
            );

            System.out.println(
                    "\n========== GRC PROJECT WORKSPACE =========="
            );

            System.out.println("1. Create a new GRC project");
            System.out.println("2. View all GRC projects");
            System.out.println("3. Add a task to a project");
            System.out.println("4. View project tasks");
            System.out.println("5. Update task status");
            System.out.println("6. View project progress");
            System.out.println("7. Return to GRC workspace");

            String choice = readText(
                    "Choose an option: "
            );

            // ========== MENU SELECTION ==========

            try {

                switch (choice) {

                    case "1" -> createProject();

                    case "2" -> viewProjects();

                    case "3" -> addTask();

                    case "4" -> viewTasks();

                    case "5" -> updateTaskStatus();

                    case "6" -> viewProgress();

                    case "7" -> running = false;

                    default -> System.out.println(
                            "Invalid option."
                    );
                }

            } catch (SecurityException e) {

                System.out.println(
                        "Access denied: " + e.getMessage()
                );

            } catch (SQLException | IOException e) {

                System.out.println(
                        "Unable to retrieve project records."
                );

            } catch (IllegalArgumentException e) {

                System.out.println(
                        "Invalid request: " + e.getMessage()
                );
            }
        }
    }

    // ========================================================
    // 4. PROJECT REGISTRATION
    // ========================================================

    private void createProject() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.REGISTER_RISK
        );

        // ========== INPUT ==========

        String name = readText("Project name: ");

        String description = readText(
                "Project description: "
        );

        System.out.println(
                "Categories: IT Risk, PCI DSS, Control Testing, "
                + "Third-Party Risk, AI Governance"
        );

        String category = readText(
                "Project category: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                projectService.createProject(
                        name,
                        description,
                        category
                )
        );
    }

    // ========================================================
    // 5. VIEWING PROJECTS
    // ========================================================

    private void viewProjects()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        List<GrcProject> projects =
                projectService.getAllProjects();

        if (projects.isEmpty()) {

            System.out.println(
                    "No GRC projects registered yet."
            );

            return;
        }

        // ========== OUTPUT ==========

        for (GrcProject project : projects) {

            System.out.println(
                    "\nProject ID: " + project.getProjectId()
            );

            System.out.println(
                    "Project: " + project.getProjectName()
            );

            System.out.println(
                    "Category: " + project.getCategory()
            );

            System.out.println(
                    "Status: " + project.getStatus()
            );

            System.out.println(
                    "Description: " + project.getDescription()
            );
        }
    }

    // ========================================================
    // 6. ADDING TASKS
    // ========================================================

    private void addTask() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        // ========== INPUT ==========

        int projectId = readPositiveInt(
                "Project ID: "
        );

        String name = readText(
                "Task name: "
        );

        String description = readText(
                "Task description: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                taskService.createTask(
                        projectId,
                        name,
                        description
                )
        );
    }

    // ========================================================
    // 7. VIEWING TASKS
    // ========================================================

    private void viewTasks()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== INPUT ==========

        int projectId = readPositiveInt(
                "Project ID: "
        );

        // ========== PROCESSING ==========

        List<ProjectTask> tasks =
                taskService.getProjectTasks(projectId);

        if (tasks.isEmpty()) {

            System.out.println(
                    "No tasks have been recorded for this project."
            );

            return;
        }

        // ========== OUTPUT ==========

        for (ProjectTask task : tasks) {

            System.out.println(
                    "\nTask ID: " + task.getTaskId()
            );

            System.out.println(
                    "Task: " + task.getTaskName()
            );

            System.out.println(
                    "Status: " + task.getStatus()
            );

            System.out.println(
                    "Description: " + task.getDescription()
            );
        }
    }

    // ========================================================
    // 8. CHANGING TASK STATUS
    // ========================================================

    private void updateTaskStatus() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.RECORD_ASSESSMENT
        );

        // ========== INPUT ==========

        int projectId = readPositiveInt(
                "Project ID: "
        );

        int taskId = readPositiveInt(
                "Task ID: "
        );

        String status = readText(
                "Status (Not Started/In Progress/Completed): "
        );

        // ========== PROCESSING ==========

        System.out.println(
                taskService.changeTaskStatus(
                        projectId,
                        taskId,
                        status
                )
        );
    }

    // ========================================================
    // 9. VIEWING PROJECT PROGRESS
    // ========================================================

    private void viewProgress()
            throws SQLException, IOException {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== INPUT ==========

        int projectId = readPositiveInt(
                "Project ID: "
        );

        // ========== OUTPUT ==========

        System.out.println(
                "Project progress: "
                + taskService.getProjectProgress(projectId)
                + "%"
        );
    }

    // ========================================================
    // 10. READING TEXT INPUT
    // ========================================================

    private String readText(String message) {

        System.out.print(message);

        return input.nextLine().trim();
    }

    // ========================================================
    // 11. READING POSITIVE NUMBERS
    // ========================================================

    private int readPositiveInt(String message) {

        try {

            int number = Integer.parseInt(
                    readText(message)
            );

            if (number > 0) {

                return number;
            }

        } catch (NumberFormatException ignored) {

            // I reject input that is not a whole number.
        }

        throw new IllegalArgumentException(
                "Enter a positive number."
        );
    }
}
