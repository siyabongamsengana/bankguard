package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SessionManager;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class ProjectAssignments {
    private final SessionManager session;
    public ProjectAssignments(SessionManager session) { this.session=session; }
    public record Assignment(int project,int action,String title,String status,String due,String assignee,String assigned) {}
    public record Event(int action,String actor,String assignee,String type,String note,String date) {}

    private int actor() {
        var identity=session.currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required.");
        return identity.accountId();
    }

    public void assign(int project,int action,String username,String reason) throws SQLException {
        int account=actor();
        String text=reason(reason);
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,account);
            var entry=StructuredWorkspace.find(db,project,action);
            if (!entry.kind().equals("remediation") || entry.due()==null || entry.status().equals("Implemented")) {
                throw new IllegalArgumentException("Choose an unfinished remediation action with a due date.");
            }
            int assignee;
            try (var q=db.prepareStatement("""
                    SELECT a.account_id FROM auth_accounts a JOIN auth_account_roles ar USING(account_id)
                    JOIN auth_roles r USING(role_id)
                    WHERE a.username=? AND a.account_status='Active' AND r.role_name='IT_OPERATIONS_MANAGER'
                    """)) {
                q.setString(1,username);
                try (var row=q.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("Choose an active IT Operations Manager username.");
                    assignee=row.getInt(1);
                }
            }
            if (current(db,project,action)==assignee) throw new IllegalArgumentException("This action is already assigned to that account.");
            store(db,project,action,account,assignee,"Assigned",text);
            db.commit();
        }
    }

    public void update(int project,int action,String type,String note) throws SQLException {
        int account=actor();
        String text=reason(note);
        try (var db=DatabaseManager.connect()) {
            if ("Escalated".equals(type)) {
                StructuredWorkspace.beginWrite(db,project,account);
                var actionRecord=StructuredWorkspace.find(db,project,action);
                if (actionRecord.due()==null || !LocalDate.parse(actionRecord.due()).isBefore(LocalDate.now())
                        || actionRecord.status().equals("Implemented")) {
                    throw new IllegalArgumentException("Only overdue, unfinished actions can be escalated.");
                }
            } else if ("Progress".equals(type)) {
                new AuthorizationService(session).requirePermission(Permission.MANAGE_REMEDIATION);
                db.setAutoCommit(false);
                try (var lock=db.prepareStatement("""
                        UPDATE grc_projects SET status=status WHERE project_id=? AND EXISTS(
                          SELECT 1 FROM workspace_current_assignments WHERE project_id=? AND action_id=? AND assignee_id=?
                        )
                        """)) {
                    lock.setInt(1,project);
                    lock.setInt(2,project);
                    lock.setInt(3,action);
                    lock.setInt(4,account);
                    if (lock.executeUpdate()!=1) throw new SecurityException("Assignment unavailable.");
                }
                ProjectLifecycle.requireActive(db,project);
                if (StructuredWorkspace.find(db,project,action).status().equals("Implemented")) {
                    throw new IllegalArgumentException("This action has already been marked implemented.");
                }
            } else throw new IllegalArgumentException("Choose an action update.");
            int assignee=current(db,project,action);
            if (assignee==0) throw new IllegalArgumentException("Assign this action first.");
            store(db,project,action,account,assignee,type,text);
            db.commit();
        }
    }

    public List<Assignment> assignments(int project) throws SQLException {
        int account=actor();
        if (project==0) new AuthorizationService(session).requirePermission(Permission.MANAGE_REMEDIATION);
        try (var db=DatabaseManager.connect()) {
            if (project!=0) StructuredWorkspace.ownership(db,project,account);
            String condition=project==0 ? "a.assignee_id=? AND a.project_id NOT IN (SELECT project_id FROM workspace_archived_projects)" : "a.project_id=?";
            try (var q=db.prepareStatement("""
                    SELECT a.project_id,a.action_id,r.title,r.status,r.due_on,u.username,a.recorded_at
                    FROM workspace_current_assignments a JOIN workspace_records r
                      ON r.project_id=a.project_id AND r.record_id=a.action_id
                    JOIN auth_accounts u ON u.account_id=a.assignee_id
                    WHERE """ + " " + condition + " ORDER BY a.event_id DESC")) {
                q.setInt(1,project==0 ? account : project);
                var result=new ArrayList<Assignment>();
                try (var rows=q.executeQuery()) {
                    while (rows.next()) result.add(new Assignment(rows.getInt(1),rows.getInt(2),rows.getString(3),
                            rows.getString(4),rows.getString(5),rows.getString(6),rows.getString(7)));
                }
                return result;
            }
        }
    }

    public List<Event> history(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            return events(db,project);
        }
    }

    static List<String> report(Connection db,int project) throws SQLException {
        return events(db,project).stream().map(e -> "ACTION "+e.action()+" / "+e.type()+" / "+e.actor()
                +" / Assignee "+e.assignee()+" / "+e.date()+"\n"+e.note()).toList();
    }

    private static List<Event> events(Connection db,int project) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT e.action_id,a.username,b.username,e.event_type,e.note,e.recorded_at FROM workspace_action_events e
                JOIN auth_accounts a ON a.account_id=e.actor_id JOIN auth_accounts b ON b.account_id=e.assignee_id
                WHERE e.project_id=? ORDER BY e.event_id DESC
                """)) {
            q.setInt(1,project);
            var result=new ArrayList<Event>();
            try (var rows=q.executeQuery()) {
                while (rows.next()) result.add(new Event(rows.getInt(1),rows.getString(2),rows.getString(3),
                        rows.getString(4),rows.getString(5),rows.getString(6)));
            }
            return result;
        }
    }

    static int current(Connection db,int project,int action) throws SQLException {
        try (var q=db.prepareStatement("SELECT assignee_id FROM workspace_current_assignments WHERE project_id=? AND action_id=?")) {
            q.setInt(1,project);
            q.setInt(2,action);
            try (var row=q.executeQuery()) { return row.next() ? row.getInt(1) : 0; }
        }
    }

    private static void store(Connection db,int project,int action,int actor,int assignee,String type,String note) throws SQLException {
        try (var q=db.prepareStatement("""
                INSERT INTO workspace_action_events(project_id,action_id,actor_id,assignee_id,event_type,note) VALUES(?,?,?,?,?,?)
                """)) {
            q.setInt(1,project);
            q.setInt(2,action);
            q.setInt(3,actor);
            q.setInt(4,assignee);
            q.setString(5,type);
            q.setString(6,note);
            q.executeUpdate();
        }
    }

    private static String reason(String reason) {
        String text=reason.strip();
        if (text.isEmpty() || text.length()>16000) throw new IllegalArgumentException("Enter a note of up to 16,000 characters.");
        return text;
    }
}
