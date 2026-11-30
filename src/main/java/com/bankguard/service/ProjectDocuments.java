package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SessionManager;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

public final class ProjectDocuments {
    public static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private final SessionManager session;

    public ProjectDocuments(SessionManager session) { this.session = session; }

    public record Evidence(int id,String name,String type,String digest,int size,String expiry,String date,String verdict) {}
    public record Assessment(String verdict,String reason,String username,String date) {}
    public record Snapshot(int id,String digest,int size,String date) {}
    public record Download(String digest,byte[] bytes,String extension) {}

    private int actor() {
        var identity=session.currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        return identity.accountId();
    }

    public void attach(int project,int evidence,String filename,String expiry,byte[] bytes) throws SQLException {
        String name=filename.strip();
        if (name.isEmpty() || name.length()>180 || name.chars().anyMatch(c -> Character.isISOControl(c) || c=='/' || c=='\\')
                || name.equals(".") || name.equals("..")) throw new IllegalArgumentException("Choose a file with a plain filename.");
        if (bytes.length==0 || bytes.length>MAX_FILE_BYTES) throw new IllegalArgumentException("Choose a file between 1 byte and 4 MiB.");
        String type=mediaType(name,bytes);
        if (!expiry.isBlank()) {
            try {
                if (!expiry.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new java.time.DateTimeException("Invalid date");
                LocalDate.parse(expiry);
            } catch (java.time.DateTimeException ex) { throw new IllegalArgumentException("Enter a valid expiry date."); }
        }
        int account=actor();
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,account);
            if (!StructuredWorkspace.find(db,project,evidence).kind().equals("evidence")) {
                throw new IllegalArgumentException("Attach files to an evidence record.");
            }
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_files(project_id,evidence_id,author_id,original_name,media_type,sha256,content,expires_on)
                    VALUES(?,?,?,?,?,?,?,?)
                    """)) {
                q.setInt(1,project);
                q.setInt(2,evidence);
                q.setInt(3,account);
                q.setString(4,name);
                q.setString(5,type);
                q.setString(6,sha256(bytes));
                q.setBytes(7,bytes);
                q.setString(8,expiry.isBlank() ? null : expiry);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    public List<Evidence> evidence(int project,int evidence) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            return evidence(db,project,evidence);
        }
    }

    static List<Evidence> evidence(Connection db,int project,int evidence) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT f.file_id,f.original_name,f.media_type,f.sha256,length(f.content),f.expires_on,f.created_at,
                       coalesce((SELECT verdict FROM workspace_file_reviews WHERE file_id=f.file_id ORDER BY review_id DESC LIMIT 1),'Unreviewed')
                FROM workspace_files f WHERE f.project_id=? AND f.evidence_id=? ORDER BY f.file_id DESC
                """)) {
            q.setInt(1,project);
            q.setInt(2,evidence);
            var result=new ArrayList<Evidence>();
            try (var rows=q.executeQuery()) {
                while (rows.next()) result.add(new Evidence(rows.getInt(1),rows.getString(2),rows.getString(3),
                        rows.getString(4),rows.getInt(5),rows.getString(6),rows.getString(7),rows.getString(8)));
            }
            return result;
        }
    }

    public List<Assessment> reviews(int project,int file) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            try (var q=db.prepareStatement("""
                    SELECT r.verdict,r.reason,a.username,r.reviewed_at FROM workspace_file_reviews r
                    JOIN workspace_files f USING(file_id) JOIN auth_accounts a ON a.account_id=r.actor_id
                    WHERE f.project_id=? AND f.file_id=? ORDER BY r.review_id DESC
                    """)) {
                q.setInt(1,project);
                q.setInt(2,file);
                var results=new ArrayList<Assessment>();
                try (var rows=q.executeQuery()) {
                    while (rows.next()) results.add(new Assessment(rows.getString(1),rows.getString(2),rows.getString(3),rows.getString(4)));
                }
                return results;
            }
        }
    }

    public void review(int project,int file,String verdict,String reason) throws SQLException {
        if (!List.of("Accepted","Rejected").contains(verdict) || reason.isBlank() || reason.length()>16000) {
            throw new IllegalArgumentException("Choose an outcome and enter review reasoning.");
        }
        int account=actor();
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,account);
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_file_reviews(file_id,actor_id,verdict,reason)
                    SELECT file_id,?,?,? FROM workspace_files WHERE project_id=? AND file_id=?
                    """)) {
                q.setInt(1,account);
                q.setString(2,verdict);
                q.setString(3,reason.strip());
                q.setInt(4,project);
                q.setInt(5,file);
                if (q.executeUpdate()!=1) throw new SecurityException("File unavailable.");
            }
            db.commit();
        }
    }

    public Download file(int project,int file) throws SQLException {
        return download(project,file,"SELECT sha256,content,media_type FROM workspace_files WHERE project_id=? AND file_id=?");
    }

    public Download snapshot(int project,int id) throws SQLException {
        return download(project,id,"SELECT sha256,content,'application/pdf' FROM workspace_report_snapshots WHERE project_id=? AND snapshot_id=?");
    }

    private Download download(int project,int id,String sql) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            try (var q=db.prepareStatement(sql)) {
                q.setInt(1,project);
                q.setInt(2,id);
                try (var row=q.executeQuery()) {
                    if (!row.next()) throw new SecurityException("Document unavailable.");
                    return checkedDownload(row);
                }
            }
        }
    }

    static Download checkedDownload(java.sql.ResultSet row) throws SQLException {
        byte[] bytes=row.getBytes(2);
        String digest=row.getString(1);
        if (!sha256(bytes).equals(digest)) throw new SQLException("Document integrity check failed");
        String extension=switch (row.getString(3)) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "text/plain" -> ".txt";
            default -> ".bin";
        };
        return new Download(digest,bytes,extension);
    }

    public void snapshot(int project,byte[] pdf) throws SQLException {
        if (pdf.length>16*1024*1024) throw new IllegalArgumentException("This PDF exceeds the 16 MiB snapshot limit.");
        int account=actor();
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.beginWrite(db,project,account);
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_report_snapshots(project_id,actor_id,sha256,content) VALUES(?,?,?,?)
                    """)) {
                q.setInt(1,project);
                q.setInt(2,account);
                q.setString(3,sha256(pdf));
                q.setBytes(4,pdf);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    public List<Snapshot> snapshots(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            StructuredWorkspace.ownership(db,project,actor());
            try (var q=db.prepareStatement("""
                    SELECT snapshot_id,sha256,length(content),created_at FROM workspace_report_snapshots
                    WHERE project_id=? ORDER BY snapshot_id DESC LIMIT 50
                    """)) {
                q.setInt(1,project);
                var result=new ArrayList<Snapshot>();
                try (var rows=q.executeQuery()) {
                    while (rows.next()) result.add(new Snapshot(rows.getInt(1),rows.getString(2),rows.getInt(3),rows.getString(4)));
                }
                return result;
            }
        }
    }

    static List<String> manifest(Connection db,int project,int evidence) throws SQLException {
        var lines=new ArrayList<String>();
        for (var file : evidence(db,project,evidence)) {
            lines.add("Attachment "+file.id()+" / "+file.name()+" / SHA-256 "+file.digest()+" / "+file.verdict()
                    +(file.expiry()==null ? "" : " / Expires "+file.expiry()));
        }
        return lines;
    }

    private static String mediaType(String name,byte[] bytes) {
        String lower=name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf") && starts(bytes,'%','P','D','F','-')) return "application/pdf";
        if (lower.endsWith(".png") && starts(bytes,137,80,78,71,13,10,26,10)) return "image/png";
        if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(bytes,255,216,255)) return "image/jpeg";
        if (lower.endsWith(".txt")) {
            try {
                var text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
                if (text.chars().noneMatch(c -> Character.isISOControl(c) && c!='\n' && c!='\r' && c!='\t')) return "text/plain";
            } catch (CharacterCodingException ignored) {
                // Reject non-UTF-8 text.
            }
        }
        throw new IllegalArgumentException("Choose a PDF, PNG, JPEG or UTF-8 text file matching its extension.");
    }

    private static boolean starts(byte[] bytes,int... prefix) {
        if (bytes.length<prefix.length) return false;
        for (int i=0;i<prefix.length;i++) if (Byte.toUnsignedInt(bytes[i])!=prefix[i]) return false;
        return true;
    }

    private static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable",ex); }
    }
}
