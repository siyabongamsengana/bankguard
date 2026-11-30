package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class ProjectWorkRepository {
    public record Work(String objectives, String notes, String findings, String evidence,
                       String recommendations, String outcome, String skills, String completedAt,
                       String updatedAt, boolean inPortfolio, String assignmentKey,
                       String answers, String submittedAt) {
        public static Work empty() {
            return new Work("", "", "", "", "", "", "", null, null, false, "", "", null);
        }
    }

    public Work find(int accountId, int projectId) throws SQLException {
        try (Connection db = DatabaseManager.connect()) {
            return find(db, accountId, projectId);
        }
    }

    public Work find(Connection db, int accountId, int projectId) throws SQLException {
        try (var statement = db.prepareStatement("""
                SELECT w.* FROM project_work w JOIN grc_projects p USING (project_id)
                WHERE p.project_id = ? AND p.owner_account_id = ?
                """)) {
            statement.setInt(1, projectId);
            statement.setInt(2, accountId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return Work.empty();
                return new Work(row.getString("objectives"), row.getString("notes"),
                        row.getString("findings"), row.getString("evidence"),
                        row.getString("recommendations"), row.getString("outcome"),
                        row.getString("skills"), row.getString("completed_at"),
                        row.getString("updated_at"), row.getBoolean("in_portfolio"),
                        row.getString("assignment_key"), row.getString("assignment_answers"),
                        row.getString("submitted_at"));
            }
        }
    }

    public boolean update(int accountId, int projectId, String name, String category,
                          String description, String status, Work work) throws SQLException {
        try (Connection db = DatabaseManager.connect()) {
            db.setAutoCommit(false);
            try (var statement = db.prepareStatement("""
                    UPDATE grc_projects SET project_name=?, category=?, description=?, status=?
                    WHERE project_id=? AND owner_account_id=?
                      AND project_id NOT IN (SELECT project_id FROM workspace_archived_projects)
                    """)) {
                statement.setString(1, name);
                statement.setString(2, category);
                statement.setString(3, description);
                statement.setString(4, status);
                statement.setInt(5, projectId);
                statement.setInt(6, accountId);
                if (statement.executeUpdate() != 1) return false;
            }
            try (var statement = db.prepareStatement("""
                    INSERT INTO project_work (project_id, objectives, notes, findings, evidence,
                        recommendations, outcome, skills, updated_at, completed_at, in_portfolio)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, datetime('now'),
                        CASE WHEN ?='Completed' THEN datetime('now') END, ?)
                    ON CONFLICT(project_id) DO UPDATE SET objectives=excluded.objectives,
                        notes=excluded.notes, findings=excluded.findings, evidence=excluded.evidence,
                        recommendations=excluded.recommendations, outcome=excluded.outcome,
                        skills=excluded.skills, updated_at=excluded.updated_at,
                        completed_at=CASE WHEN excluded.completed_at IS NOT NULL
                            THEN COALESCE(project_work.completed_at, excluded.completed_at) END,
                        in_portfolio=excluded.in_portfolio
                    """)) {
                statement.setInt(1, projectId);
                statement.setString(2, work.objectives());
                statement.setString(3, work.notes());
                statement.setString(4, work.findings());
                statement.setString(5, work.evidence());
                statement.setString(6, work.recommendations());
                statement.setString(7, work.outcome());
                statement.setString(8, work.skills());
                statement.setString(9, status);
                statement.setBoolean(10, work.inPortfolio() && status.equals("Completed"));
                statement.executeUpdate();
            }
            db.commit();
            return true;
        }
    }

    public boolean saveAssignment(int accountId, int projectId, String key, String answers,
                                  boolean submit) throws SQLException {
        try (Connection db = DatabaseManager.connect();
             var statement = db.prepareStatement("""
                INSERT INTO project_work (project_id, assignment_key, assignment_answers,
                    updated_at, submitted_at)
                SELECT project_id, ?, ?, datetime('now'), CASE WHEN ? THEN datetime('now') END
                FROM grc_projects WHERE project_id=? AND owner_account_id=?
                      AND project_id NOT IN (SELECT project_id FROM workspace_archived_projects)
                ON CONFLICT(project_id) DO UPDATE SET assignment_key=excluded.assignment_key,
                    assignment_answers=excluded.assignment_answers, updated_at=excluded.updated_at,
                    submitted_at=excluded.submitted_at
                WHERE project_work.assignment_key IN ('', excluded.assignment_key)
                """)) {
            statement.setString(1, key);
            statement.setString(2, answers);
            statement.setBoolean(3, submit);
            statement.setInt(4, projectId);
            statement.setInt(5, accountId);
            return statement.executeUpdate() == 1;
        }
    }
}
