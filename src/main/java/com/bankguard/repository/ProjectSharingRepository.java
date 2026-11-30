package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ProjectSharingRepository {
    public record SharedProject(int id, String name, String category, String description, String status,
                                String owner, int totalTasks, int completedTasks) {}

    public List<SharedProject> findShared(int accountId) throws SQLException {
        var projects = new ArrayList<SharedProject>();
        try (var db = DatabaseManager.connect();
             var query = db.prepareStatement("""
                     SELECT p.project_id, p.project_name, p.category, p.description, p.status, a.username,
                        count(t.task_id), count(CASE WHEN t.status='Completed' THEN 1 END)
                     FROM project_members m
                     JOIN grc_projects p USING (project_id)
                     JOIN auth_accounts a ON a.account_id=p.owner_account_id
                     LEFT JOIN grc_project_tasks t USING(project_id)
                     WHERE m.account_id=?
                     GROUP BY p.project_id ORDER BY p.project_id DESC
                     """)) {
            query.setInt(1, accountId);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    projects.add(new SharedProject(rows.getInt(1), rows.getString(2), rows.getString(3),
                            rows.getString(4), rows.getString(5), rows.getString(6),
                            rows.getInt(7), rows.getInt(8)));
                }
            }
        }
        return List.copyOf(projects);
    }

    public List<String> findMembers(int accountId, int projectId) throws SQLException {
        var members = new ArrayList<String>();
        try (var db = DatabaseManager.connect();
             var query = db.prepareStatement("""
                     SELECT a.username FROM project_members m JOIN grc_projects p USING(project_id)
                     JOIN auth_accounts a ON a.account_id=m.account_id
                     WHERE p.project_id=? AND p.owner_account_id=? ORDER BY a.username
                     """)) {
            query.setInt(1, projectId);
            query.setInt(2, accountId);
            try (var rows = query.executeQuery()) {
                while (rows.next()) members.add(rows.getString(1));
            }
        }
        return List.copyOf(members);
    }

    public boolean changeMembership(int accountId, int projectId, String username, boolean share)
            throws SQLException {
        String sql = share ? """
                INSERT OR IGNORE INTO project_members (project_id, account_id)
                SELECT p.project_id, a.account_id FROM grc_projects p, auth_accounts a
                WHERE p.project_id=? AND p.owner_account_id=? AND a.username=?
                    AND p.project_id NOT IN (SELECT project_id FROM workspace_archived_projects)
                    AND a.account_status='Active' AND a.account_id<>p.owner_account_id
                """ : """
                DELETE FROM project_members WHERE project_id IN (
                    SELECT project_id FROM grc_projects WHERE project_id=? AND owner_account_id=?
                ) AND account_id=(SELECT account_id FROM auth_accounts WHERE username=?)
                """;
        try (var db = DatabaseManager.connect(); var statement = db.prepareStatement(sql)) {
            statement.setInt(1, projectId);
            statement.setInt(2, accountId);
            statement.setString(3, username);
            return statement.executeUpdate() == 1;
        }
    }
}
