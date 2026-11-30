package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SessionManager;
import java.sql.Connection;
import java.io.IOException;
import java.io.Writer;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class StructuredWorkspace {
    public static final List<String> REGISTERS = Stream.concat(
            Stream.of("scope","risk","control","assessment","evidence","finding","remediation","decision"),
            DomainRegisters.TYPES.stream()).toList();
    public static final int PAGE_SIZE = 25;
    private final SessionManager session;

    public StructuredWorkspace(SessionManager session) {
        this.session = session;
    }

    public record Entry(int id, String kind, String reference, String title, String narrative,
                        String owner, String requirement, String due, String status, String severity,
                        Integer likelihood, Integer impact, Integer residualLikelihood,
                        Integer residualImpact, int revision, String updated) {
        public Integer inherentScore() { return likelihood == null ? null : likelihood * impact; }
        public Integer residualScore() { return residualLikelihood == null ? null : residualLikelihood * residualImpact; }
    }
    public record Detail(Entry entry, List<Entry> links, List<Entry> backlinks, Map<String,String> fields) {}
    public record Field(String key, String label) {}
    public record Response(int stage, int record, String text, String feedback, String date) {}
    public record Event(int record, int revision, String snapshot, String date, String actor) {}
    public record Info(String name, String category, String status, String owner, String created,
                       Map<String, Integer> totals, int overdue, int openFindings, int highRisks, int pendingEvidence) {}

    public static List<Field> fields(String kind) {
        if (DomainRegisters.TYPES.contains(kind)) return DomainRegisters.fieldsFor(kind);
        return switch (kind) {
            case "scope" -> List.of(new Field("organisation","Organisation"), new Field("boundary","Systems and boundaries"),
                    new Field("exclusions","Exclusions"), new Field("stakeholders","Stakeholders"), new Field("framework","Framework"));
            case "finding" -> List.of(new Field("systems","Affected systems"), new Field("observation","Observation"),
                    new Field("expected","Expected condition"), new Field("actual","Actual condition"),
                    new Field("root_cause","Root cause"), new Field("business_impact","Business impact"),
                    new Field("treatment","Recommended treatment"));
            case "evidence" -> List.of(new Field("source","Source"), new Field("type","Evidence type"),
                    new Field("collected","Date collected"), new Field("period","Period covered"),
                    new Field("supplier","Evidence supplier"), new Field("review_notes","Review notes"),
                    new Field("citation","File reference or citation"));
            case "risk" -> List.of(new Field("process","Business process and assets"), new Field("threat","Threat and vulnerability"),
                    new Field("appetite","Risk appetite reference"), new Field("treatment","Proposed treatment and rationale"),
                    new Field("residual_basis","Basis for residual assessment"));
            case "control" -> List.of(new Field("objective","Control objective"), new Field("frequency","Frequency"),
                    new Field("procedure","Expected procedure"), new Field("evidence","Evidence needed"));
            case "assessment" -> List.of(new Field("period","Assessment period"), new Field("method","Test method"),
                    new Field("sample","Population and sample selection"), new Field("expected","Expected result"),
                    new Field("actual","Actual result and exceptions"), new Field("conclusion","Conclusion rationale"));
            case "remediation" -> List.of(new Field("priority","Priority"), new Field("progress","Implementation progress"),
                    new Field("extension","Deadline extension and justification"), new Field("verification","Verification needed"));
            case "decision" -> List.of(new Field("maker","Reported decision maker"), new Field("decision","Decision or escalation"),
                    new Field("conditions","Conditions and evidence"), new Field("review_date","Review or expiry date"));
            default -> List.of();
        };
    }

    private int actor() {
        var identity = session.currentIdentity();
        if (identity == null) throw new SecurityException("Login required");
        return identity.accountId();
    }

    static String ownership(Connection db, int project, int account) throws SQLException {
        try (var query = db.prepareStatement("SELECT project_name FROM grc_projects WHERE project_id=? AND owner_account_id=?")) {
            query.setInt(1, project);
            query.setInt(2, account);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new SecurityException("Project unavailable");
                return rows.getString(1);
            }
        }
    }

    // An owner-scoped write obtains the SQLite write lock before reads used in a mutation.
    static void beginWrite(Connection db, int project, int account) throws SQLException {
        lockProject(db,project,account);
        ProjectLifecycle.requireActive(db,project);
    }

    static void lockProject(Connection db,int project,int account) throws SQLException {
        db.setAutoCommit(false);
        try (var query = db.prepareStatement("UPDATE grc_projects SET status=status WHERE project_id=? AND owner_account_id=?")) {
            query.setInt(1, project);
            query.setInt(2, account);
            if (query.executeUpdate() == 0) throw new SecurityException("Project unavailable");
        }
    }

    public Info overview(int project) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
            Map<String, Integer> totals = new LinkedHashMap<>();
            try (var query = db.prepareStatement("SELECT coalesce(d.domain,w.kind),count(*) FROM workspace_records w LEFT JOIN workspace_domains d USING(project_id,record_id) WHERE w.project_id=? GROUP BY 1")) {
                query.setInt(1, project);
                try (var rows = query.executeQuery()) {
                    while (rows.next()) totals.put(rows.getString(1), rows.getInt(2));
                }
            }
            try (var query = db.prepareStatement("""
                    SELECT p.project_name,p.category,p.status,a.username,p.created_at,
                      (SELECT count(*) FROM workspace_records WHERE project_id=p.project_id
                        AND kind='remediation' AND status<>'Implemented' AND due_on<date('now','localtime')),
                      (SELECT count(*) FROM workspace_records WHERE project_id=p.project_id AND kind='finding' AND status NOT IN ('Draft','Closed')),
                      (SELECT count(*) FROM workspace_records WHERE project_id=p.project_id AND kind='risk'
                        AND COALESCE(residual_likelihood*residual_impact,likelihood*impact)>=15),
                      (SELECT count(*) FROM workspace_records WHERE project_id=p.project_id AND kind='evidence' AND status='Requested')
                    FROM grc_projects p JOIN auth_accounts a ON a.account_id=p.owner_account_id WHERE p.project_id=?
                    """)) {
                query.setInt(1, project);
                try (var row = query.executeQuery()) {
                    row.next();
                    return new Info(row.getString(1),row.getString(2),row.getString(3),row.getString(4),
                            row.getString(5),totals,row.getInt(6),row.getInt(7),row.getInt(8),row.getInt(9));
                }
            }
        }
    }

    public List<Entry> list(int project, String kind, String keyword, String status, int offset) throws SQLException {
        if (!REGISTERS.contains(kind) || offset < 0) throw new IllegalArgumentException("Choose a register and page.");
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
            try (var query = db.prepareStatement("""
                    SELECT w.*,coalesce(d.domain,w.kind) AS register_kind FROM workspace_records w
                    LEFT JOIN workspace_domains d USING(project_id,record_id)
                    WHERE w.project_id=? AND coalesce(d.domain,w.kind)=?
                      AND (?='' OR status=?)
                      AND (?='' OR instr(lower(reference || ' ' || title || ' ' || owner || ' ' || requirement || ' ' || narrative),lower(?))>0)
                    ORDER BY record_id DESC LIMIT ? OFFSET ?
                    """)) {
                query.setInt(1, project);
                query.setString(2, kind);
                query.setString(3, status);
                query.setString(4, status);
                query.setString(5, keyword);
                query.setString(6, keyword);
                query.setInt(7, PAGE_SIZE + 1);
                query.setInt(8, offset);
                return read(query);
            }
        }
    }

    public Detail detail(int project, int id) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
            Entry entry = find(db, project, id);
            return new Detail(entry, related(db, project, id, false), related(db, project, id, true), readFields(db,project,id));
        }
    }

    public int save(int project, Entry input, List<Integer> links, Map<String,String> details) throws SQLException {
        Entry entry = validate(input);
        var allowedFields = fields(entry.kind()).stream().map(Field::key).toList();
        if (!allowedFields.containsAll(details.keySet()) || details.values().stream().anyMatch(value -> value.length() > 4000)) {
            throw new IllegalArgumentException("Detailed fields support up to 4,000 characters each.");
        }
        if (links.size() > 100 || links.stream().distinct().count() != links.size()) {
            throw new IllegalArgumentException("Use up to 100 distinct related record IDs.");
        }
        try (var db = DatabaseManager.connect()) {
            int account = actor();
            beginWrite(db, project, account);
            for (int link : links) {
                if (link == entry.id()) throw new IllegalArgumentException("A record cannot link to itself.");
                find(db, project, link);
            }
            int id = entry.id() == 0 ? nextId(db, project) : entry.id();
            if (entry.id() != 0) {
                Entry previous = find(db,project,id);
                if (previous.status().equals("Closed")) {
                    throw new IllegalArgumentException("Reopen the finding through Reviews before editing it.");
                }
                if (!previous.kind().equals(entry.kind())) {
                    throw new IllegalArgumentException("Record type cannot change.");
                }
                if (entry.kind().equals("remediation") && previous.due() != null
                        && !java.util.Objects.equals(previous.due(),entry.due())
                        && (entry.due() == null || details.getOrDefault("extension","").isBlank()
                            || details.get("extension").equals(readFields(db,project,id).get("extension")))) {
                    throw new IllegalArgumentException("Enter a new deadline and a fresh extension justification.");
                }
            }
            try (var query = db.prepareStatement("SELECT 1 FROM workspace_records WHERE project_id=? AND reference=? AND record_id<>?")) {
                query.setInt(1, project);
                query.setString(2, entry.reference());
                query.setInt(3, id);
                try (var row = query.executeQuery()) {
                    if (row.next()) throw new IllegalArgumentException("This reference is already used in the project.");
                }
            }
            String sql = entry.id() == 0 ? """
                    INSERT INTO workspace_records(reference,title,narrative,owner,requirement,due_on,status,severity,
                      likelihood,impact,residual_likelihood,residual_impact,project_id,record_id,kind)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """ : """
                    UPDATE workspace_records SET reference=?,title=?,narrative=?,owner=?,requirement=?,due_on=?,status=?,
                      severity=?,likelihood=?,impact=?,residual_likelihood=?,residual_impact=?,revision=revision+1,
                      updated_at=strftime('%Y-%m-%dT%H:%M:%fZ','now')
                    WHERE project_id=? AND record_id=? AND revision=?
                    """;
            try (var query = db.prepareStatement(sql)) {
                query.setString(1, entry.reference());
                query.setString(2, entry.title());
                query.setString(3, entry.narrative());
                query.setString(4, entry.owner());
                query.setString(5, entry.requirement());
                query.setString(6, entry.due());
                query.setString(7, entry.status());
                query.setString(8, entry.severity());
                query.setObject(9, entry.likelihood());
                query.setObject(10, entry.impact());
                query.setObject(11, entry.residualLikelihood());
                query.setObject(12, entry.residualImpact());
                query.setInt(13, project);
                query.setInt(14, id);
                if (entry.id() == 0) query.setString(15, DomainRegisters.TYPES.contains(entry.kind()) ? "scope" : entry.kind());
                else query.setInt(15, entry.revision());
                if (query.executeUpdate() != 1) {
                    throw new IllegalArgumentException("This record changed. Reopen it before editing.");
                }
            }
            if (entry.id()==0 && DomainRegisters.TYPES.contains(entry.kind())) {
                try (var q=db.prepareStatement("INSERT INTO workspace_domains(project_id,record_id,domain) VALUES(?,?,?)")) {
                    q.setInt(1,project);
                    q.setInt(2,id);
                    q.setString(3,entry.kind());
                    q.executeUpdate();
                }
            }
            try (var delete = db.prepareStatement("DELETE FROM workspace_links WHERE project_id=? AND record_id=?");
                 var insert = db.prepareStatement("INSERT INTO workspace_links VALUES(?,?,?)")) {
                delete.setInt(1, project);
                delete.setInt(2, id);
                delete.executeUpdate();
                for (int link : links) {
                    insert.setInt(1, project);
                    insert.setInt(2, id);
                    insert.setInt(3, link);
                    insert.addBatch();
                }
                insert.executeBatch();
            }
            try (var clear = db.prepareStatement("DELETE FROM workspace_record_details WHERE project_id=? AND record_id=?");
                 var insert = db.prepareStatement("INSERT INTO workspace_record_details VALUES(?,?,?,?)")) {
                clear.setInt(1, project);
                clear.setInt(2, id);
                clear.executeUpdate();
                for (var detail : details.entrySet()) {
                    if (detail.getValue().isBlank()) continue;
                    insert.setInt(1, project);
                    insert.setInt(2, id);
                    insert.setString(3, detail.getKey());
                    insert.setString(4, detail.getValue());
                    insert.addBatch();
                }
                insert.executeBatch();
            }
            Entry saved = find(db, project, id);
            try (var event = db.prepareStatement("""
                    INSERT INTO workspace_history(project_id,record_id,actor_id,revision,snapshot) VALUES(?,?,?,?,?)
                    """)) {
                event.setInt(1, project);
                event.setInt(2, id);
                event.setInt(3, account);
                event.setInt(4, saved.revision());
                event.setString(5, describe(saved,details) + "\nRelated record IDs: " + links);
                event.executeUpdate();
            }
            db.commit();
            return id;
        }
    }

    public WorkspaceScenario.Definition scenario(int project) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db,project,actor());
            return scenario(db,project);
        }
    }

    private static WorkspaceScenario.Definition scenario(Connection db,int project) throws SQLException {
        try (var q=db.prepareStatement("SELECT scenario FROM workspace_scenario_selection WHERE project_id=?")) {
            q.setInt(1,project);
            try (var row=q.executeQuery()) {
                return WorkspaceScenario.definition(row.next() ? row.getString(1) : WorkspaceScenario.KEY);
            }
        }
    }

    public void selectScenario(int project,String key) throws SQLException {
        WorkspaceScenario.definition(key);
        try (var db=DatabaseManager.connect()) {
            beginWrite(db,project,actor());
            if (!responses(db,project).isEmpty()) throw new IllegalArgumentException("Use a new project for a different scenario after submitting a stage.");
            try (var q=db.prepareStatement("""
                    INSERT INTO workspace_scenario_selection(project_id,scenario) VALUES(?,?)
                    ON CONFLICT(project_id) DO UPDATE SET scenario=excluded.scenario
                    """)) {
                q.setInt(1,project);
                q.setString(2,key);
                q.executeUpdate();
            }
            db.commit();
        }
    }

    public List<Response> responses(int project) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
            return responses(db, project);
        }
    }

    private static List<Response> responses(Connection db, int project) throws SQLException {
        var items = new ArrayList<Response>();
        try (var query = db.prepareStatement("""
                SELECT stage, record_id, response, feedback, submitted_at FROM workspace_responses
                WHERE project_id=? AND scenario=? ORDER BY stage
                """)) {
            query.setInt(1, project);
            query.setString(2, scenario(db,project).key());
            try (var rows = query.executeQuery()) {
                while (rows.next()) items.add(new Response(rows.getInt(1),rows.getInt(2),rows.getString(3),
                        rows.getString(4),rows.getString(5)));
            }
        }
        return items;
    }

    public record AttemptStage(int attempt,String scenario,int stage,String response,String feedback,String snapshot,String archived) {}

    public List<AttemptStage> attempts(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            ownership(db,project,actor());
            return attempts(db,project);
        }
    }

    private static List<AttemptStage> attempts(Connection db,int project) throws SQLException {
        try (var q=db.prepareStatement("""
                SELECT a.attempt_id,a.scenario,r.stage,r.response,r.feedback,r.record_snapshot,a.archived_at
                FROM workspace_attempts a JOIN workspace_attempt_responses r USING(attempt_id)
                WHERE a.project_id=? ORDER BY a.attempt_id DESC,r.stage
                """)) {
            q.setInt(1,project);
            var rows=new ArrayList<AttemptStage>();
            try (var r=q.executeQuery()) {
                while (r.next()) rows.add(new AttemptStage(r.getInt(1),r.getString(2),r.getInt(3),r.getString(4),
                        r.getString(5),r.getString(6),r.getString(7)));
            }
            return rows;
        }
    }

    public void reattempt(int project) throws SQLException {
        try (var db=DatabaseManager.connect()) {
            beginWrite(db,project,actor());
            var definition=scenario(db,project);
            var submitted=responses(db,project);
            if (submitted.size()!=definition.stages().size()) {
                throw new IllegalArgumentException("Complete the active attempt before starting another.");
            }
            try (var q=db.prepareStatement("INSERT INTO workspace_attempts(project_id,scenario) VALUES(?,?)")) {
                q.setInt(1,project);
                q.setString(2,definition.key());
                q.executeUpdate();
            }
            int id;
            try (var q=db.createStatement(); var r=q.executeQuery("SELECT last_insert_rowid()")) {
                r.next();
                id=r.getInt(1);
            }
            try (var q=db.prepareStatement("INSERT INTO workspace_attempt_responses VALUES(?,?,?,?,?,?,?)")) {
                for (var response : submitted) {
                    q.setInt(1,id);
                    q.setInt(2,response.stage());
                    q.setInt(3,response.record());
                    q.setString(4,response.text());
                    q.setString(5,response.feedback());
                    q.setString(6,response.date());
                    q.setString(7,describe(find(db,project,response.record()),readFields(db,project,response.record())));
                    q.addBatch();
                }
                q.executeBatch();
            }
            try (var q=db.prepareStatement("DELETE FROM workspace_responses WHERE project_id=? AND scenario=?")) {
                q.setInt(1,project);
                q.setString(2,definition.key());
                if (q.executeUpdate()!=submitted.size()) throw new SQLException("Attempt count changed");
            }
            db.commit();
        }
    }

    public void advance(int project, int stage, int id, String response) throws SQLException {
        if (stage < 0 || response.isBlank() || response.length() > 16000) {
            throw new IllegalArgumentException("Write a response of up to 16,000 characters.");
        }
        try (var db = DatabaseManager.connect()) {
            beginWrite(db, project, actor());
            var scenario = scenario(db,project);
            if (stage >= scenario.stages().size()) throw new IllegalArgumentException("This scenario is complete.");
            var definition = scenario.stages().get(stage);
            var prior = responses(db, project);
            if (prior.size() != stage) throw new IllegalArgumentException("Open the current stage before submitting.");
            Entry entry = find(db, project, id);
            if (!entry.kind().equals(definition.register()) || entry.status().equals("Draft") ||
                    prior.stream().anyMatch(saved -> saved.record() == id)) {
                throw new IllegalArgumentException("Use a distinct, non-draft record from the requested register.");
            }
            List<Entry> links = related(db,project,id,false);
            if (scenario.key().equals(WorkspaceScenario.KEY)) {
                if (stage == 3 && (!(entry.reference().equalsIgnoreCase(WorkspaceScenario.KEY)
                        || (!attempts(db,project).isEmpty() && entry.reference().matches("(?i)UDB-PCI-001-R[0-9]+")))
                        || links.stream().noneMatch(link -> link.id() == prior.get(1).record())
                        || links.stream().noneMatch(link -> link.id() == prior.get(2).record()))) {
                    throw new IllegalArgumentException("Use UDB-PCI-001 (or UDB-PCI-001-R followed by a number for a reattempt) and link the earlier evidence and risk.");
                }
                if (stage >= 4 && links.stream().noneMatch(link -> link.id() == prior.get(3).record())) {
                    throw new IllegalArgumentException("Link this record to the scenario finding.");
                }
                if (stage == 5) {
                    Entry action = find(db, project, prior.get(4).record());
                    if (!entry.status().equals("Escalated") || action.due() == null || action.status().equals("Implemented")
                            || !java.time.LocalDate.parse(action.due()).isBefore(java.time.LocalDate.now())
                            || links.stream().noneMatch(link -> link.id() == action.id())) {
                        throw new IllegalArgumentException("Link an overdue, unfinished action and record an escalation.");
                    }
                }
                if (stage == 6 && !entry.status().equals("Documented")) {
                    throw new IllegalArgumentException("Save the fictional management decision as documented.");
                }
                if (stage == 7 && !entry.status().equals("Requested")) {
                    throw new IllegalArgumentException("Save the missing evidence as a request.");
                }
                if (stage == 8 && (!List.of("Not tested","Inconclusive").contains(entry.status())
                        || links.stream().noneMatch(link -> link.id() == prior.get(7).record()))) {
                    throw new IllegalArgumentException("Link the open evidence request and keep the retest inconclusive or untested.");
                }
            } else if (stage > 0 && links.stream().noneMatch(link -> link.id() == prior.get(stage-1).record())) {
                throw new IllegalArgumentException("Link the previous stage's record to this deliverable.");
            }
            try (var insert = db.prepareStatement("""
                    INSERT INTO workspace_responses(project_id,scenario,stage,record_id,response,feedback)
                    VALUES(?,?,?,?,?,?)
                    """)) {
                insert.setInt(1, project);
                insert.setString(2, scenario.key());
                insert.setInt(3, stage);
                insert.setInt(4, id);
                insert.setString(5, response);
                insert.setString(6, WorkspaceScenario.feedback(definition,response));
                insert.executeUpdate();
            }
            db.commit();
        }
    }

    public List<Event> history(int project, int offset) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
            var result = new ArrayList<Event>();
            try (var query = db.prepareStatement("""
                    SELECT h.record_id,h.revision,h.snapshot,h.recorded_at,a.username
                    FROM workspace_history h JOIN auth_accounts a ON a.account_id=h.actor_id
                    WHERE h.project_id=? ORDER BY h.event_id DESC LIMIT ? OFFSET ?
                    """)) {
                query.setInt(1, project);
                query.setInt(2, PAGE_SIZE + 1);
                query.setInt(3, offset);
                try (var rows = query.executeQuery()) {
                    while (rows.next()) result.add(new Event(rows.getInt(1),rows.getInt(2),rows.getString(3),
                            rows.getString(4),rows.getString(5)));
                }
            }
            return result;
        }
    }

    public void authorize(int project) throws SQLException {
        try (var db = DatabaseManager.connect()) {
            ownership(db, project, actor());
        }
    }

    public record LearningProgress(int project,String name,String scenario,int submitted) {}

    public List<LearningProgress> learningProgress() throws SQLException {
        try (var db=DatabaseManager.connect(); var query=db.prepareStatement("""
                SELECT p.project_id,p.project_name,coalesce(s.scenario,?),count(r.stage)
                FROM grc_projects p LEFT JOIN workspace_scenario_selection s USING(project_id)
                LEFT JOIN workspace_responses r ON r.project_id=p.project_id AND r.scenario=coalesce(s.scenario,?)
                WHERE p.owner_account_id=? AND p.project_id NOT IN (SELECT project_id FROM workspace_archived_projects)
                GROUP BY p.project_id ORDER BY p.project_id DESC LIMIT 100
                """)) {
            query.setString(1,WorkspaceScenario.KEY);
            query.setString(2,WorkspaceScenario.KEY);
            query.setInt(3,actor());
            var result=new ArrayList<LearningProgress>();
            try (var rows=query.executeQuery()) {
                while (rows.next()) result.add(new LearningProgress(rows.getInt(1),rows.getString(2),rows.getString(3),rows.getInt(4)));
            }
            return result;
        }
    }

    public record Dashboard(int openFindings,int highRisks,int evidenceRequests,int overdue,
                            int pendingReviews,int submittedStages,int startedScenarios) {}

    public Dashboard dashboard() throws SQLException {
        try (var db=DatabaseManager.connect(); var query=db.prepareStatement("""
                WITH owned AS (SELECT project_id FROM grc_projects WHERE owner_account_id=? AND project_id NOT IN (SELECT project_id FROM workspace_archived_projects))
                SELECT
                  (SELECT count(*) FROM workspace_records JOIN owned USING(project_id)
                    WHERE kind='finding' AND status NOT IN ('Draft','Closed')),
                  (SELECT count(*) FROM workspace_records JOIN owned USING(project_id)
                    WHERE kind='risk' AND coalesce(residual_likelihood*residual_impact,likelihood*impact)>=15),
                  (SELECT count(*) FROM workspace_records JOIN owned USING(project_id)
                    WHERE kind='evidence' AND status='Requested'),
                  (SELECT count(*) FROM workspace_records JOIN owned USING(project_id)
                    WHERE kind='remediation' AND status<>'Implemented' AND due_on<date('now','localtime')),
                  (SELECT count(*) FROM workspace_reviews JOIN owned USING(project_id)
                    LEFT JOIN workspace_review_decisions USING(review_id) WHERE outcome IS NULL),
                  (SELECT count(*) FROM workspace_responses JOIN owned USING(project_id)),
                  (SELECT count(DISTINCT project_id) FROM workspace_responses JOIN owned USING(project_id))
                """)) {
            query.setInt(1,actor());
            try (var row=query.executeQuery()) {
                row.next();
                return new Dashboard(row.getInt(1),row.getInt(2),row.getInt(3),row.getInt(4),
                        row.getInt(5),row.getInt(6),row.getInt(7));
            }
        }
    }

    public void exportCsv(int project,String kind,Writer out) throws SQLException,IOException {
        if (!REGISTERS.contains(kind)) throw new IllegalArgumentException("Choose a register.");
        try (var db=DatabaseManager.connect()) {
            ownership(db,project,actor());
            try (var q=db.prepareStatement("""
                    SELECT w.*,coalesce(d.domain,w.kind) AS register_kind FROM workspace_records w
                    LEFT JOIN workspace_domains d USING(project_id,record_id)
                    WHERE w.project_id=? AND coalesce(d.domain,w.kind)=? ORDER BY record_id
                    """)) {
                q.setInt(1,project);
                q.setString(2,kind);
                out.write("Record,Reference,Title,Status,Owner,Requirement,Due,Severity,Inherent score,Residual score,Revision,Narrative\r\n");
                try (var rows=q.executeQuery()) {
                    while (rows.next()) {
                        Entry e=entry(rows);
                        out.write(String.join(",",Stream.of(e.id(),e.reference(),e.title(),e.status(),e.owner(),
                                e.requirement(),e.due(),e.severity(),e.inherentScore(),e.residualScore(),e.revision(),e.narrative())
                                .map(StructuredWorkspace::csvCell).toList()));
                        out.write("\r\n");
                    }
                }
            }
        }
    }

    private static String csvCell(Object value) {
        if (value==null) return "\"\"";
        String text=value.toString();
        if (text.matches("(?s)^[\\p{Z}\\s\uFEFF]*[=+@＝＋－＠-].*")
                || (!text.isEmpty() && "\t\r\n".indexOf(text.charAt(0))>=0)) {
            text="'"+text;
        }
        return "\""+text.replace("\"","\"\"")+"\"";
    }

    public List<String> report(Connection db, int project) throws SQLException {
        ownership(db, project, actor());
        var lines = new ArrayList<String>();
        try (var query = db.prepareStatement("SELECT w.*,coalesce(d.domain,w.kind) AS register_kind FROM workspace_records w LEFT JOIN workspace_domains d USING(project_id,record_id) WHERE w.project_id=? ORDER BY register_kind,record_id")) {
            query.setInt(1, project);
            for (Entry entry : read(query)) {
                var links = related(db,project,entry.id(),false);
                lines.add(describe(entry,readFields(db,project,entry.id())) + (links.isEmpty() ? "" : "\nRelated: " +
                        String.join(", ", links.stream().map(Entry::reference).toList())));
                if (entry.kind().equals("evidence")) lines.addAll(ProjectDocuments.manifest(db,project,entry.id()));
            }
        }
        var scenario = scenario(db,project);
        for (Response response : responses(db, project)) {
            var stage = scenario.stages().get(response.stage());
            lines.add("Fictional simulation / " + stage.title() + "\n" + stage.document()
                    + "\n" + response.text() + "\n" + response.feedback());
        }
        for (var stage : attempts(db,project)) {
            lines.add("EARLIER SIMULATION ATTEMPT " + stage.attempt() + " / " + stage.scenario()
                    + " / Stage " + (stage.stage()+1) + " / " + stage.archived()
                    + "\n" + stage.response() + "\n" + stage.feedback() + "\n" + stage.snapshot());
        }
        lines.addAll(ProjectReviews.report(db,project));
        lines.addAll(ProjectAssignments.report(db,project));
        lines.addAll(ProjectRiskAcceptance.report(db,project));
        for (var event : ProjectLifecycle.history(db,project)) {
            lines.add("PROJECT " + (event.archived() ? "ARCHIVED" : "RESTORED") + " / " + event.time() + "\n" + event.reason());
        }
        return lines;
    }

    static String describe(Entry e, Map<String,String> details) {
        StringBuilder text = new StringBuilder(e.kind().toUpperCase(Locale.ROOT)).append(" ")
                .append(e.reference()).append(" / ").append(e.title()).append("\n")
                .append(e.status()).append(" / Revision ").append(e.revision()).append(" / ").append(e.updated());
        if (!e.owner().isBlank()) text.append(" / Owner: ").append(e.owner());
        if (e.due() != null) text.append(" / Due: ").append(e.due());
        if (!e.requirement().isBlank()) text.append(" / Requirement: ").append(e.requirement());
        if (e.severity() != null) text.append(" / Severity: ").append(e.severity());
        if (e.inherentScore() != null) text.append(" / Inherent: ").append(e.likelihood()).append(" × ")
                .append(e.impact()).append(" = ").append(e.inherentScore());
        if (e.residualScore() != null) text.append(" / Residual: ").append(e.residualLikelihood()).append(" × ")
                .append(e.residualImpact()).append(" = ").append(e.residualScore());
        for (Field field : fields(e.kind())) {
            String value = details.getOrDefault(field.key(),"");
            if (!value.isBlank()) text.append("\n").append(field.label()).append(": ").append(value);
        }
        return text.append("\n").append(e.narrative()).toString();
    }

    public static List<String> statuses(String kind) {
        if (DomainRegisters.TYPES.contains(kind)) return DomainRegisters.statuses(kind);
        return switch (kind) {
            case "risk" -> List.of("Draft","Open","Treatment planned","Monitoring");
            case "finding" -> List.of("Draft","Open","Under investigation","In remediation","Awaiting verification","Reopened");
            case "remediation" -> List.of("Draft","Planned","In progress","Implemented","Reopened");
            case "assessment" -> List.of("Draft","Not tested","Effective","Ineffective","Partially effective","Inconclusive");
            case "evidence" -> List.of("Draft","Requested","Collected","Reviewed","Rejected");
            case "decision" -> List.of("Draft","Documented","Escalated");
            case "control", "scope" -> List.of("Draft","Active","Superseded");
            default -> throw new IllegalArgumentException("Unknown register.");
        };
    }

    private static Entry validate(Entry e) {
        if (!statuses(e.kind()).contains(e.status()) || !e.reference().matches("[A-Za-z0-9._-]{1,80}")
                || e.title().isBlank() || e.title().length() > 200 || e.narrative().length() > 32000
                || e.owner().length() > 160 || e.requirement().length() > 240
                || (!e.status().equals("Draft") && e.narrative().isBlank())) {
            throw new IllegalArgumentException("Check the required fields, reference and field lengths.");
        }
        if (e.due() != null) {
            try { java.time.LocalDate.parse(e.due()); }
            catch (java.time.DateTimeException ex) { throw new IllegalArgumentException("Use a valid due date."); }
            if (!e.due().matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException("Use a valid due date.");
        }
        if (e.kind().equals("remediation") && !e.status().equals("Draft") && (e.owner().isBlank() || e.due() == null)) {
            throw new IllegalArgumentException("Set an owner and due date before leaving draft status.");
        }
        if ((e.severity() != null && !List.of("Low","Medium","High","Critical").contains(e.severity()))
                || !validScore(e.likelihood(),e.impact()) || !validScore(e.residualLikelihood(),e.residualImpact())) {
            throw new IllegalArgumentException("Enter severity and paired likelihood and impact values from 1 to 5.");
        }
        return e;
    }

    private static boolean validScore(Integer likelihood, Integer impact) {
        return likelihood == null ? impact == null : impact != null && likelihood >= 1 && likelihood <= 5
                && impact >= 1 && impact <= 5;
    }

    private static int nextId(Connection db, int project) throws SQLException {
        try (var q = db.prepareStatement("SELECT coalesce(max(record_id),0)+1 FROM workspace_records WHERE project_id=?")) {
            q.setInt(1, project);
            try (var row = q.executeQuery()) { row.next(); return row.getInt(1); }
        }
    }

    static Entry find(Connection db, int project, int id) throws SQLException {
        try (var q = db.prepareStatement("SELECT w.*,coalesce(d.domain,w.kind) AS register_kind FROM workspace_records w LEFT JOIN workspace_domains d USING(project_id,record_id) WHERE w.project_id=? AND w.record_id=?")) {
            q.setInt(1, project);
            q.setInt(2, id);
            try (var rows = q.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("Record is unavailable in this project.");
                return entry(rows);
            }
        }
    }

    static Map<String,String> readFields(Connection db,int project,int record) throws SQLException {
        Map<String,String> fields = new LinkedHashMap<>();
        try (var q = db.prepareStatement("SELECT field,value FROM workspace_record_details WHERE project_id=? AND record_id=?")) {
            q.setInt(1, project);
            q.setInt(2, record);
            try (var rows = q.executeQuery()) {
                while (rows.next()) fields.put(rows.getString(1),rows.getString(2));
            }
        }
        return fields;
    }

    static List<Entry> related(Connection db, int project, int id, boolean reverse) throws SQLException {
        String sql = reverse
                ? "SELECT r.*,coalesce(d.domain,r.kind) AS register_kind FROM workspace_links l JOIN workspace_records r ON r.project_id=l.project_id AND r.record_id=l.record_id LEFT JOIN workspace_domains d ON d.project_id=r.project_id AND d.record_id=r.record_id WHERE l.project_id=? AND l.related_id=? ORDER BY r.record_id"
                : "SELECT r.*,coalesce(d.domain,r.kind) AS register_kind FROM workspace_links l JOIN workspace_records r ON r.project_id=l.project_id AND r.record_id=l.related_id LEFT JOIN workspace_domains d ON d.project_id=r.project_id AND d.record_id=r.record_id WHERE l.project_id=? AND l.record_id=? ORDER BY r.record_id";
        try (var q = db.prepareStatement(sql)) {
            q.setInt(1, project);
            q.setInt(2, id);
            return read(q);
        }
    }

    private static List<Entry> read(java.sql.PreparedStatement q) throws SQLException {
        var entries = new ArrayList<Entry>();
        try (var rows = q.executeQuery()) {
            while (rows.next()) entries.add(entry(rows));
        }
        return entries;
    }

    private static Entry entry(ResultSet rows) throws SQLException {
        return new Entry(rows.getInt("record_id"),rows.getString("register_kind"),rows.getString("reference"),
                rows.getString("title"),rows.getString("narrative"),rows.getString("owner"),
                rows.getString("requirement"),rows.getString("due_on"),rows.getString("status"),
                rows.getString("severity"),(Integer) rows.getObject("likelihood"),(Integer) rows.getObject("impact"),
                (Integer) rows.getObject("residual_likelihood"),(Integer) rows.getObject("residual_impact"),
                rows.getInt("revision"),rows.getString("updated_at"));
    }
}
