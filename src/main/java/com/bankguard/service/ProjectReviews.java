package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SessionManager;
import com.bankguard.service.StructuredWorkspace.Entry;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class ProjectReviews {
    private final SessionManager session;

    public ProjectReviews(SessionManager session) { this.session = session; }

    public record Review(int id, int project, int finding, int reviewer, String username,
                         String contents, String snapshot, String outcome, String reason,
                         String requested, String decided) {}
    private record ReviewPackage(String revisionKey, String contents, List<String> actionOwners, List<Integer> assignedAccounts, List<Integer> files) {}

    private SessionManager.Identity identity() {
        var identity = session.currentIdentity();
        if (identity == null) throw new SecurityException("Sign in first.");
        return identity;
    }

    public void request(int project, int finding, String username) throws SQLException {
        int owner = identity().accountId();
        try (var db = DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,owner);
            int reviewer = eligibleReviewer(db,username);
            if (reviewer == owner) throw new IllegalArgumentException("Choose an independent reviewer other than yourself.");
            ReviewPackage records = reviewPackage(db,project,finding);
            String reviewerName = employeeName(db,reviewer);
            if (records.assignedAccounts().contains(reviewer) || records.actionOwners().stream().anyMatch(assignee -> username.equalsIgnoreCase(assignee) ||
                    reviewerName.equalsIgnoreCase(assignee))) {
                throw new IllegalArgumentException("Choose a reviewer other than a remediation assignee.");
            }
            try (var q = db.prepareStatement("""
                    SELECT 1 FROM workspace_reviews r LEFT JOIN workspace_review_decisions d USING(review_id)
                    WHERE r.project_id=? AND r.finding_id=? AND d.review_id IS NULL
                    """)) {
                q.setInt(1,project);
                q.setInt(2,finding);
                try (var rows = q.executeQuery()) {
                    if (rows.next()) throw new IllegalArgumentException("Withdraw the pending review before requesting another.");
                }
            }
            try (var q = db.prepareStatement("""
                    INSERT INTO workspace_reviews(project_id,finding_id,requester_id,reviewer_id,package,snapshot)
                    VALUES(?,?,?,?,?,?)
                    """)) {
                q.setInt(1,project);
                q.setInt(2,finding);
                q.setInt(3,owner);
                q.setInt(4,reviewer);
                q.setString(5,records.contents());
                q.setString(6,records.revisionKey());
                q.executeUpdate();
            }
            int review;
            try (var statement=db.createStatement(); var row=statement.executeQuery("SELECT last_insert_rowid()")) {
                row.next();
                review=row.getInt(1);
            }
            try (var grant=db.prepareStatement("INSERT INTO workspace_review_files(review_id,file_id) VALUES(?,?)")) {
                for (int file : records.files()) {
                    grant.setInt(1,review);
                    grant.setInt(2,file);
                    grant.addBatch();
                }
                grant.executeBatch();
            }
            db.commit();
        }
    }

    public List<Review> owned(int project) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,identity().accountId());
            return reviews(db,"r.project_id=?",project);
        }
    }

    public List<Review> inbox() throws SQLException {
        requireReviewer();
        try (var db = DatabaseManager.connect()) {
            return reviews(db,"r.reviewer_id=? AND coalesce(d.outcome,'')<>'Withdrawn'",identity().accountId());
        }
    }

    public record ReviewFile(int id,String name) {}

    private static final String FILE_SCOPE = """
            FROM workspace_review_files g JOIN workspace_reviews r USING(review_id)
            JOIN workspace_files f ON f.file_id=g.file_id AND f.project_id=r.project_id
            WHERE r.reviewer_id=? AND r.review_id=? AND r.requester_id<>r.reviewer_id
            AND NOT EXISTS (SELECT 1 FROM workspace_review_decisions d WHERE d.review_id=r.review_id)
            AND r.project_id NOT IN (SELECT project_id FROM workspace_archived_projects)
            AND EXISTS (SELECT 1 FROM auth_accounts a JOIN auth_account_roles ar USING(account_id)
                JOIN auth_roles roles USING(role_id) WHERE a.account_id=r.reviewer_id
                AND a.account_status='Active' AND roles.role_name='INDEPENDENT_REVIEWER')
            """;

    public List<ReviewFile> files(int review) throws SQLException {
        requireReviewer();
        try (var db=DatabaseManager.connect(); var query=db.prepareStatement("SELECT f.file_id,f.original_name " + FILE_SCOPE)) {
            query.setInt(1,identity().accountId());
            query.setInt(2,review);
            var result=new ArrayList<ReviewFile>();
            try (var rows=query.executeQuery()) {
                while (rows.next()) result.add(new ReviewFile(rows.getInt(1),rows.getString(2)));
            }
            return result;
        }
    }

    public ProjectDocuments.Download file(int review,int file) throws SQLException {
        requireReviewer();
        try (var db=DatabaseManager.connect(); var query=db.prepareStatement(
                "SELECT f.sha256,f.content,f.media_type " + FILE_SCOPE + " AND f.file_id=?")) {
            query.setInt(1,identity().accountId());
            query.setInt(2,review);
            query.setInt(3,file);
            try (var row=query.executeQuery()) {
                if (!row.next()) throw new SecurityException("Attachment unavailable.");
                return ProjectDocuments.checkedDownload(row);
            }
        }
    }

    public void decide(int id, String outcome, String reason) throws SQLException {
        requireReviewer();
        if (!List.of("Verified","Rejected").contains(outcome)) throw new IllegalArgumentException("Choose a review decision.");
        String text = reasoning(reason);
        var actor = identity();
        try (var db = DatabaseManager.connect()) {
            db.setAutoCommit(false);
            // Acquire the write lock before checking mutable records and role membership.
            try (var lock = db.prepareStatement("UPDATE workspace_reviews SET reviewer_id=reviewer_id WHERE review_id=? AND reviewer_id=?")) {
                lock.setInt(1,id);
                lock.setInt(2,actor.accountId());
                if (lock.executeUpdate()!=1) throw new SecurityException("Review unavailable.");
            }
            Review review = requireReview(db,id);
            requirePending(review);
            ProjectLifecycle.requireActive(db,review.project());
            if (eligibleReviewer(db,actor.username()) != actor.accountId()) throw new SecurityException("Review permission required.");
            if (outcome.equals("Verified")) {
                var current=reviewPackage(db,review.project(),review.finding());
                if (current.assignedAccounts().contains(actor.accountId())) {
                    throw new SecurityException("Remediation assignees cannot verify their own action.");
                }
                if (!review.snapshot().equals(current.revisionKey()) && !review.snapshot().equals(legacySnapshot(current.revisionKey()))) {
                    throw new IllegalArgumentException("The finding package changed. Ask the owner for a new review.");
                }
            }
            insertDecision(db,id,actor.accountId(),outcome,text);
            db.commit();
        }
    }

    public void withdraw(int project, int id, String reason) throws SQLException {
        int owner = identity().accountId();
        try (var db = DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,owner);
            Review review = requireReview(db,id);
            if (review.project()!=project) throw new SecurityException("Review unavailable.");
            requirePending(review);
            insertDecision(db,id,owner,"Withdrawn",reasoning(reason));
            db.commit();
        }
    }

    public void changeClosure(int project, int finding, boolean close, String reason) throws SQLException {
        int owner = identity().accountId();
        String text = reasoning(reason);
        try (var db = DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,owner);
            Entry entry = StructuredWorkspace.find(db,project,finding);
            if (!entry.kind().equals("finding") || close == entry.status().equals("Closed")) {
                throw new IllegalArgumentException("This finding cannot make that transition.");
            }
            int reviewId = 0;
            if (close) {
                String key = reviewPackage(db,project,finding).revisionKey();
                try (var q = db.prepareStatement("""
                        SELECT r.review_id FROM workspace_reviews r JOIN workspace_review_decisions d USING(review_id)
                        WHERE r.project_id=? AND r.finding_id=? AND (r.snapshot=? OR r.snapshot=?) AND d.outcome='Verified'
                          AND d.actor_id=r.reviewer_id AND d.actor_id<>r.requester_id ORDER BY r.review_id DESC LIMIT 1
                        """)) {
                    q.setInt(1,project);
                    q.setInt(2,finding);
                    q.setString(3,key);
                    q.setString(4,legacySnapshot(key));
                    try (var row = q.executeQuery()) {
                        if (!row.next()) throw new IllegalArgumentException("A current independent verification is required.");
                        reviewId=row.getInt(1);
                    }
                }
            }
            String status = close ? "Closed" : "Reopened";
            try (var q=db.prepareStatement("""
                    UPDATE workspace_records SET status=?,revision=revision+1,
                        updated_at=strftime('%Y-%m-%dT%H:%M:%fZ','now') WHERE project_id=? AND record_id=?
                    """)) {
                q.setString(1,status);
                q.setInt(2,project);
                q.setInt(3,finding);
                q.executeUpdate();
            }
            Entry saved = StructuredWorkspace.find(db,project,finding);
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_history(project_id,record_id,actor_id,revision,snapshot) VALUES(?,?,?,?,?)
                    """)) {
                q.setInt(1,project);
                q.setInt(2,finding);
                q.setInt(3,owner);
                q.setInt(4,saved.revision());
                q.setString(5,status + (close ? " / Independent review " + reviewId : "") + " / " + text);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    static List<String> report(Connection db,int project) throws SQLException {
        var lines = new ArrayList<>(reviews(db,"r.project_id=?",project).stream().map(r -> "INDEPENDENT REVIEW " + r.id()
                + " / Finding record " + r.finding() + " / Reviewer " + r.username()
                + " / " + r.outcome() + "\n" + r.requested() + " / " + r.decided() + "\n" + r.reason()).toList());
        try (var query = db.prepareStatement("""
                SELECT h.record_id,h.snapshot,h.recorded_at,a.username FROM workspace_history h
                JOIN auth_accounts a ON a.account_id=h.actor_id
                WHERE h.project_id=? AND (h.snapshot LIKE 'Closed / Independent review %' OR h.snapshot LIKE 'Reopened / %')
                ORDER BY h.event_id
                """)) {
            query.setInt(1,project);
            try (var rows=query.executeQuery()) {
                while (rows.next()) lines.add("Finding " + rows.getInt(1) + " / " + rows.getString(3)
                        + " / " + rows.getString(4) + "\n" + rows.getString(2));
            }
        }
        return lines;
    }

    private static ReviewPackage reviewPackage(Connection db,int project,int finding) throws SQLException {
        Entry entry = StructuredWorkspace.find(db,project,finding);
        if (!entry.kind().equals("finding") || List.of("Draft","Closed").contains(entry.status())) {
            throw new IllegalArgumentException("Select an open finding.");
        }
        List<Entry> actions = connected(db,project,finding,"remediation");
        if (actions.isEmpty()) throw new IllegalArgumentException("Link corrective actions to this finding.");
        var included = new ArrayList<Entry>();
        included.add(entry);
        for (Entry action : actions) {
            if (!action.status().equals("Implemented")) throw new IllegalArgumentException("Implement every linked action before review.");
            List<Entry> evidence = connected(db,project,action.id(),"evidence");
            boolean currentEvidence=false;
            for (Entry item : evidence) {
                if (!List.of("Collected","Reviewed").contains(item.status())) continue;
                var files=ProjectDocuments.evidence(db,project,item.id());
                if (files.isEmpty() || files.stream().anyMatch(file -> !file.verdict().equals("Rejected") &&
                        (file.expiry()==null || !java.time.LocalDate.parse(file.expiry()).isBefore(java.time.LocalDate.now())))) {
                    currentEvidence=true;
                    break;
                }
            }
            if (!currentEvidence) throw new IllegalArgumentException("Link current, collected implementation evidence to every action.");
            included.add(action);
            included.addAll(evidence);
        }
        included.addAll(connected(db,project,finding,"evidence"));
        included.addAll(connected(db,project,finding,"assessment"));
        var unique = included.stream().distinct().sorted(Comparator.comparingInt(Entry::id)).toList();
        StringBuilder text = new StringBuilder();
        var fileKeys=new ArrayList<String>();
        var fileIds=new ArrayList<Integer>();
        for (Entry record : unique) {
            text.append(StructuredWorkspace.describe(record,StructuredWorkspace.readFields(db,project,record.id()))).append("\n\n");
            if (record.kind().equals("evidence")) {
                for (var file : ProjectDocuments.evidence(db,project,record.id())) {
                    text.append("Attachment ").append(file.id()).append(" / ").append(file.name())
                            .append(" / SHA-256 ").append(file.digest()).append(" / ").append(file.verdict()).append("\n");
                    fileIds.add(file.id());
                    fileKeys.add(file.id()+":"+file.digest()+":"+file.verdict());
                }
            }
            if (text.length() > 1_000_000) throw new IllegalArgumentException("This finding's review package exceeds the supported size.");
        }
        String key = String.join(",",unique.stream().map(record -> record.id()+":"+record.revision()).toList());
        var assignees=new ArrayList<Integer>();
        for (Entry action : actions) assignees.add(ProjectAssignments.current(db,project,action.id()));
        return new ReviewPackage(key + "/assignees:" + assignees + (fileKeys.isEmpty() ? "" : "/files:" + fileKeys),text.toString(),
                actions.stream().map(Entry::owner).toList(),assignees,fileIds);
    }

    private static String legacySnapshot(String key) {
        int boundary=key.indexOf("/assignees:");
        String suffix=key.substring(boundary);
        return suffix.matches("/assignees:\\[0(?:, 0)*\\]") ? key.substring(0,boundary) : "";
    }

    private static List<Entry> connected(Connection db,int project,int id,String kind) throws SQLException {
        return Stream.concat(StructuredWorkspace.related(db,project,id,false).stream(),
                        StructuredWorkspace.related(db,project,id,true).stream())
                .filter(entry -> entry.kind().equals(kind)).distinct().toList();
    }

    private static String employeeName(Connection db,int account) throws SQLException {
        try (var q=db.prepareStatement("SELECT u.name FROM auth_accounts a JOIN users u ON u.user_id=a.employee_id WHERE a.account_id=?")) {
            q.setInt(1,account);
            try (var row=q.executeQuery()) {
                if (!row.next()) throw new SecurityException("Reviewer unavailable.");
                return row.getString(1).strip();
            }
        }
    }

    private static int eligibleReviewer(Connection db,String username) throws SQLException {
        try (var q = db.prepareStatement("""
                SELECT a.account_id FROM auth_accounts a JOIN auth_account_roles ar USING(account_id)
                JOIN auth_roles r USING(role_id)
                WHERE a.username=? AND a.account_status='Active' AND r.role_name='INDEPENDENT_REVIEWER'
                """)) {
            q.setString(1,username);
            try (var row=q.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException("Choose an active Independent Reviewer account.");
                return row.getInt(1);
            }
        }
    }

    private void requireReviewer() {
        new AuthorizationService(session).requirePermission(Permission.VERIFY_REMEDIATION);
    }
    private static Review requireReview(Connection db,int id) throws SQLException {
        List<Review> rows=reviews(db,"r.review_id=?",id);
        if (rows.isEmpty()) throw new SecurityException("Review unavailable.");
        return rows.get(0);
    }
    private static List<Review> reviews(Connection db,String condition,int id) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT r.review_id,r.project_id,r.finding_id,r.reviewer_id,a.username,r.package,r.snapshot,
                    coalesce(d.outcome,'Pending'),coalesce(d.reasoning,''),r.requested_at,coalesce(d.decided_at,'')
                FROM workspace_reviews r JOIN auth_accounts a ON a.account_id=r.reviewer_id
                LEFT JOIN workspace_review_decisions d USING(review_id)
                WHERE """ + " " + condition + " ORDER BY r.review_id DESC")) {
            q.setInt(1,id);
            var result = new ArrayList<Review>();
            try (var rows=q.executeQuery()) {
                while (rows.next()) result.add(new Review(rows.getInt(1),rows.getInt(2),rows.getInt(3),rows.getInt(4),
                        rows.getString(5),rows.getString(6),rows.getString(7),rows.getString(8),rows.getString(9),
                        rows.getString(10),rows.getString(11)));
            }
            return result;
        }
    }
    private static void requirePending(Review review) {
        if (!review.outcome().equals("Pending")) throw new IllegalArgumentException("This request already has a decision.");
    }
    private static String reasoning(String reason) {
        String text=reason.strip();
        if (text.isEmpty() || text.length()>16000) throw new IllegalArgumentException("Enter reasoning of up to 16,000 characters.");
        return text;
    }
    private static void insertDecision(Connection db,int review,int actor,String outcome,String reason) throws SQLException {
        try (var q=db.prepareStatement("INSERT INTO workspace_review_decisions(review_id,actor_id,outcome,reasoning) VALUES(?,?,?,?)")) {
            q.setInt(1,review);
            q.setInt(2,actor);
            q.setString(3,outcome);
            q.setString(4,reason);
            q.executeUpdate();
        }
    }
}
