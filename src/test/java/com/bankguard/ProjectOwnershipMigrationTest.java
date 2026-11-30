package com.bankguard;

import com.bankguard.database.DatabaseManager;
import com.bankguard.database.SqlLoader;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SessionManager;
import com.bankguard.service.GrcProjectService;
import com.bankguard.service.ProjectTaskService;
import com.bankguard.web.WebAccountProvisioning;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ProjectOwnershipMigrationTest {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();
    private final String original = System.getProperty("bankguard.db.url");
    private static final String PASSWORD = "Example-Local-Project-Password";

    @After public void restoreDatabase() {
        if (original == null) System.clearProperty("bankguard.db.url");
        else System.setProperty("bankguard.db.url", original);
    }

    @Test public void migratesPreOwnershipDataAndKeepsNewProjectsPrivateAcrossEntryPoints() throws Exception {
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + directory.newFile("legacy.db"));
        try (var db = DatabaseManager.connect(); var sql = db.createStatement()) {
            for (String statement : SqlLoader.loadSql("/sql/migrations/add_grc_projects.sql").split(";")) {
                if (!statement.isBlank()) sql.execute(statement);
            }
            sql.execute("INSERT INTO grc_projects (project_name, description, category) VALUES ('Legacy', 'Prior records', 'Risk')");
            sql.execute("INSERT INTO grc_project_tasks (project_id, task_name) VALUES (1, 'Legacy task')");
        }
        assertTrue(new DatabaseManager().createTables());
        assertTrue(new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();
        WebAccountProvisioning.firstAdministrator("Local Admin", "local-admin", PASSWORD.toCharArray());
        var admin = login("local-admin");
        WebAccountProvisioning.createEmployee(admin, "First Analyst", "first-analyst", PASSWORD.toCharArray(), "RISK_ANALYST");
        WebAccountProvisioning.createEmployee(admin, "Second Analyst", "second-analyst", PASSWORD.toCharArray(), "RISK_ANALYST");
        var owner = login("first-analyst");
        var other = login("second-analyst");

        assertEquals("Legacy", new GrcProjectService(owner).getAllProjects().get(0).getProjectName());
        assertEquals("Legacy task", new ProjectTaskService(owner).getProjectTasks(1).get(0).getTaskName());
        assertTrue(new GrcProjectService(owner, true).getAllProjects().isEmpty());
        assertTrue(new GrcProjectService(owner, true).createProject("Private", "Saved work", "Risk").contains("success"));
        assertTrue(new ProjectTaskService(owner, true).createTask(2, "Review", "Read notes").contains("success"));
        assertEquals(1, new ProjectTaskService(owner).getProjectTasks(2).size());
        assertFalse(new GrcProjectService(other).projectExists(2));
        assertTrue(new ProjectTaskService(other).getProjectTasks(2).isEmpty());
        assertTrue(new ProjectTaskService(other).changeTaskStatus(2, 2, "Completed").contains("not found"));
        assertEquals("Not Started", new ProjectTaskService(owner).getProjectTasks(2).get(0).getStatus());
    }

    private static SessionManager login(String username) {
        var session = new SessionManager();
        assertTrue(session.login(username, PASSWORD.toCharArray()));
        return session;
    }
}
