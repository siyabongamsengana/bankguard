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

public final class ProjectRiskAcceptance {
    private final SessionManager session;
    public ProjectRiskAcceptance(SessionManager session) { this.session=session; }

    public record Request(int id,int project,int risk,int revision,int currentRevision,String approver,
                          String packageText,String justification,String requested,String outcome,
                          String rationale,String conditions,String reviewOn,String decided) {
        public String status() {
            if (!outcome.equals("Accepted")) return outcome;
            if (revision!=currentRevision) return "Superseded by risk edit";
            return LocalDate.parse(reviewOn).isBefore(LocalDate.now()) ? "Review overdue" : "Accepted";
        }
    }

    private int actor() {
        var identity=session.currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required.");
        return identity.accountId();
    }

    public void request(int project,int risk,String username,String justification) throws SQLException {
        int actor=actor();
        String rationale=required(justification);
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,actor);
            var entry=StructuredWorkspace.find(db,project,risk);
            if (!entry.kind().equals("risk") || entry.status().equals("Draft") || entry.residualScore()==null) {
                throw new IllegalArgumentException("Choose a non-draft risk with a residual assessment.");
            }
            int approver=0;
            try (var q=db.prepareStatement("""
                    SELECT a.account_id FROM auth_accounts a JOIN auth_account_roles ar USING(account_id)
                    JOIN auth_roles r USING(role_id) WHERE a.username=? AND a.account_status='Active' AND r.role_name='CRO'
                    """)) {
                q.setString(1,username);
                try (var row=q.executeQuery()) { if (row.next()) approver=row.getInt(1); }
            }
            if (approver==0 || approver==actor) throw new IllegalArgumentException("Choose a separate active CRO account.");
            try (var q=db.prepareStatement("""
                    SELECT 1 FROM workspace_risk_requests r LEFT JOIN workspace_risk_decisions d USING(request_id)
                    WHERE r.project_id=? AND r.risk_id=? AND
                    (d.request_id IS NULL OR (d.outcome='Accepted' AND r.revision=? AND d.review_on>=date('now','localtime')))
                    """)) {
                q.setInt(1,project);
                q.setInt(2,risk);
                q.setInt(3,entry.revision());
                try (var row=q.executeQuery()) {
                    if (row.next()) throw new IllegalArgumentException("A pending request or current acceptance already exists.");
                }
            }
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_risk_requests(project_id,risk_id,revision,requester_id,approver_id,package,justification)
                    VALUES(?,?,?,?,?,?,?)
                    """)) {
                q.setInt(1,project);
                q.setInt(2,risk);
                q.setInt(3,entry.revision());
                q.setInt(4,actor);
                q.setInt(5,approver);
                q.setString(6,StructuredWorkspace.describe(entry,StructuredWorkspace.readFields(db,project,risk)));
                q.setString(7,rationale);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    public void decide(int request,String outcome,String rationale,String conditions,String reviewOn) throws SQLException {
        int account=new AuthorizationService(session).requirePermission(Permission.APPROVE_RISK_DECISION).accountId();
        String reason=required(rationale);
        String terms="";
        String date=null;
        if (outcome.equals("Accepted")) {
            terms=required(conditions);
            try {
                if (!reviewOn.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || LocalDate.parse(reviewOn).isBefore(LocalDate.now())) {
                    throw new java.time.DateTimeException("Invalid date");
                }
            } catch (java.time.DateTimeException ex) { throw new IllegalArgumentException("Enter a review date today or later."); }
            date=reviewOn;
        } else if (!outcome.equals("Declined")) {
            throw new IllegalArgumentException("Choose Accepted or Declined.");
        }
        try (var db=DatabaseManager.connect()) {
            db.setAutoCommit(false);
            try (var lock=db.prepareStatement("""
                    UPDATE workspace_risk_requests SET approver_id=approver_id WHERE request_id=? AND approver_id=?
                    AND EXISTS(SELECT 1 FROM auth_accounts a JOIN auth_account_roles ar USING(account_id)
                       JOIN auth_roles r USING(role_id) WHERE a.account_id=approver_id
                       AND a.account_status='Active' AND r.role_name='CRO')
                    """)) {
                lock.setInt(1,request);
                lock.setInt(2,account);
                if (lock.executeUpdate()!=1) throw new SecurityException("Request unavailable.");
            }
            Request row=list(db,"r.request_id=?",request).get(0);
            ProjectLifecycle.requireActive(db,row.project());
            requirePending(row);
            if (outcome.equals("Accepted") && row.revision()!=row.currentRevision()) {
                throw new IllegalArgumentException("The risk changed after submission.");
            }
            insert(db,request,account,outcome,reason,terms,date);
            db.commit();
        }
    }

    public void withdraw(int project,int request,String rationale) throws SQLException {
        int account=actor();
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,account);
            Request row=list(db,"r.request_id=?",request).stream().findFirst()
                    .orElseThrow(() -> new SecurityException("Request unavailable."));
            if (row.project()!=project) throw new SecurityException("Request unavailable.");
            requirePending(row);
            insert(db,request,account,"Withdrawn",required(rationale),"",null);
            db.commit();
        }
    }

    public List<Request> list(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            if (project==0) {
                int account=new AuthorizationService(session).requirePermission(Permission.APPROVE_RISK_DECISION).accountId();
                return list(db,"r.approver_id=? AND coalesce(d.outcome,'')<>'Withdrawn'",account);
            }
            StructuredWorkspace.ownership(db,project,actor());
            return list(db,"r.project_id=?",project);
        }
    }

    static List<String> report(Connection db,int project) throws SQLException {
        return list(db,"r.project_id=?",project).stream().map(r -> "PROJECT RISK ACCEPTANCE / Risk "+r.risk()
                +" / "+r.status()+" / "+r.approver()+" / "+r.decided()+"\n"+r.rationale()+"\n"+r.conditions()
                +(r.reviewOn()==null ? "" : "\nReview date: "+r.reviewOn())).toList();
    }

    private static List<Request> list(Connection db,String condition,int id) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT r.request_id,r.project_id,r.risk_id,r.revision,w.revision,a.username,r.package,r.justification,
                 r.requested_at,coalesce(d.outcome,'Pending'),d.rationale,d.conditions,d.review_on,coalesce(d.decided_at,'')
                FROM workspace_risk_requests r JOIN auth_accounts a ON a.account_id=r.approver_id
                JOIN workspace_records w ON w.project_id=r.project_id AND w.record_id=r.risk_id
                LEFT JOIN workspace_risk_decisions d USING(request_id) WHERE """ + " " + condition + " ORDER BY r.request_id DESC")) {
            q.setInt(1,id);
            var result=new ArrayList<Request>();
            try (var rows=q.executeQuery()) {
                while (rows.next()) result.add(new Request(rows.getInt(1),rows.getInt(2),rows.getInt(3),rows.getInt(4),
                        rows.getInt(5),rows.getString(6),rows.getString(7),rows.getString(8),rows.getString(9),
                        rows.getString(10),rows.getString(11),rows.getString(12),rows.getString(13),rows.getString(14)));
            }
            return result;
        }
    }

    private static String required(String value) {
        String text=value.strip();
        if (text.isEmpty() || text.length()>16000) throw new IllegalArgumentException("Enter the required explanation, up to 16,000 characters.");
        return text;
    }

    private static void requirePending(Request request) {
        if (!request.outcome().equals("Pending")) throw new IllegalArgumentException("This request has a decision.");
    }

    private static void insert(Connection db,int request,int actor,String outcome,String rationale,String conditions,String date)
            throws SQLException {
        try (var q=db.prepareStatement("""
                INSERT INTO workspace_risk_decisions(request_id,actor_id,outcome,rationale,conditions,review_on) VALUES(?,?,?,?,?,?)
                """)) {
            q.setInt(1,request);
            q.setInt(2,actor);
            q.setString(3,outcome);
            q.setString(4,rationale);
            q.setString(5,conditions);
            q.setString(6,date);
            q.executeUpdate();
        }
    }
}
