package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SessionManager;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ProjectLifecycle {
    private final SessionManager session;
    public ProjectLifecycle(SessionManager session) { this.session=session; }
    public record Event(boolean archived,String reason,String time) {}

    private int actor() {
        var identity=session.currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required.");
        return identity.accountId();
    }

    public List<Event> history(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            return history(db,project);
        }
    }

    static List<Event> history(Connection db,int project) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT archived,reason,changed_at FROM workspace_lifecycle WHERE project_id=?
                ORDER BY event_id DESC
                """)) {
            q.setInt(1,project);
            var result=new ArrayList<Event>();
            try (var rows=q.executeQuery()) {
                while (rows.next()) result.add(new Event(rows.getBoolean(1),rows.getString(2),rows.getString(3)));
            }
            return result;
        }
    }

    public void change(int project,boolean archive,String reason) throws SQLException {
        String text=reason.strip();
        if (text.isEmpty() || text.length()>16000) throw new IllegalArgumentException("Enter a reason of up to 16,000 characters.");
        int account=actor();
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.lockProject(db,project,account);
            if (archived(db,project)==archive) throw new IllegalArgumentException("The project is already in that state.");
            try (var q=db.prepareStatement("INSERT INTO workspace_lifecycle(project_id,actor_id,archived,reason) VALUES(?,?,?,?)")) {
                q.setInt(1,project);
                q.setInt(2,account);
                q.setBoolean(3,archive);
                q.setString(4,text);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    static boolean archived(Connection db,int project) throws SQLException {
        try (var q=db.prepareStatement("SELECT 1 FROM workspace_archived_projects WHERE project_id=?")) {
            q.setInt(1,project);
            try (var rows=q.executeQuery()) { return rows.next(); }
        }
    }

    static void requireActive(Connection db,int project) throws SQLException {
        if (archived(db,project)) throw new IllegalArgumentException("Restore this archived project before changing it.");
    }
}
