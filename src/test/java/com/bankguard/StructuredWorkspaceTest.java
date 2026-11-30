package com.bankguard;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SessionManager;
import com.bankguard.service.GrcProjectService;
import com.bankguard.service.ProjectReviews;
import com.bankguard.service.ProjectDocuments;
import com.bankguard.service.ProjectLifecycle;
import com.bankguard.service.ProjectAssignments;
import com.bankguard.service.ProjectRiskAcceptance;
import com.bankguard.service.WorkspaceScenario;
import com.bankguard.service.StructuredWorkspace;
import com.bankguard.service.StructuredWorkspace.Entry;
import com.bankguard.web.WebAccountProvisioning;
import java.util.List;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class StructuredWorkspaceTest {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();
    private final String original = System.getProperty("bankguard.db.url");
    private static final String PASSWORD = "Example-Local-Register-Password";
    private StructuredWorkspace workspace;
    private StructuredWorkspace other;
    private SessionManager ownerSession;
    private SessionManager reviewerSession;
    private SessionManager outsiderSession;

    @Before public void prepare() throws Exception {
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + directory.newFile("structured.db"));
        assertTrue(new DatabaseManager().createTables());
        assertTrue(new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();
        WebAccountProvisioning.firstAdministrator("Owner", "record-owner", PASSWORD.toCharArray());
        var session = login("record-owner");
        ownerSession = session;
        WebAccountProvisioning.createEmployee(session,"Auditor","record-auditor",PASSWORD.toCharArray(),"INTERNAL_AUDITOR");
        var projects = new GrcProjectService(session,true);
        assertTrue(projects.createProject("Structured", "Demo", "PCI DSS").contains("success"));
        assertTrue(projects.createProject("Second project", "Demo", "PCI DSS").contains("success"));
        workspace = new StructuredWorkspace(session);
        outsiderSession = login("record-auditor");
        other = new StructuredWorkspace(outsiderSession);
        WebAccountProvisioning.createEmployee(session,"Reviewer","record-reviewer",PASSWORD.toCharArray(),"INDEPENDENT_REVIEWER");
        reviewerSession = login("record-reviewer");
    }

    @After public void restoreProperty() {
        if (original == null) System.clearProperty("bankguard.db.url");
        else System.setProperty("bankguard.db.url",original);
    }

    @Test public void paginatesLinkedFindingsAndPreservesLongRevisions() throws Exception {
        String narrative = "Initial observation.\n".repeat(900) + "Original tail";
        int evidence = workspace.save(1, entry("evidence","SEG-005","Collected","Test evidence"),List.of(),Map.of());
        for (int i = 0; i < 52; i++) {
            workspace.save(1,entry("finding","F-"+i,"Open",narrative),List.of(evidence),Map.of("root_cause","Old rule"));
        }
        assertEquals(53, workspace.overview(1).totals().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(26,workspace.list(1,"finding","","Open",0).size());
        assertEquals(2,workspace.list(1,"finding","","Open",50).size());
        assertEquals(11,workspace.list(1,"finding","F-1","Open",0).size());
        assertEquals(52,workspace.detail(1,evidence).backlinks().size());
        var detail = workspace.detail(1,2);
        assertEquals(narrative,detail.entry().narrative());
        assertEquals("Old rule",detail.fields().get("root_cause"));
        Entry update = new Entry(2,"finding","F-0","Updated","Investigation note","IT","",null,"In remediation",
                "High",4,5,2,3,detail.entry().revision(),null);
        workspace.save(1,update,List.of(evidence),Map.of("root_cause","Legacy firewall rule"));
        assertEquals(Integer.valueOf(20),workspace.detail(1,2).entry().inherentScore());
        assertEquals(Integer.valueOf(6),workspace.detail(1,2).entry().residualScore());
        assertThrows(IllegalArgumentException.class,() -> workspace.save(1,update,List.of(evidence),Map.of()));
        assertTrue(workspace.history(1,50).stream().anyMatch(event -> event.snapshot().contains("Original tail")));
        assertThrows(IllegalArgumentException.class,() -> workspace.save(2,entry("finding","OTHER","Open","Cross link"),
                List.of(evidence),Map.of()));
        assertThrows(SecurityException.class,() -> other.detail(1,2));
        assertThrows(SecurityException.class,() -> other.save(1,update,List.of(),Map.of()));
        assertThrows(IllegalArgumentException.class,() -> workspace.save(1,entry("finding","CLOSE","Closed","Unreviewed"),
                List.of(),Map.of()));
    }

    @Test public void rejectsOutOfOrderAndDuplicateSimulationSubmissions() throws Exception {
        int scope = workspace.save(1,entry("scope","SCOPE","Active","Shared service"),List.of(),Map.of());
        assertThrows(IllegalArgumentException.class,() -> workspace.advance(1,1,scope,"Skip scope"));
        workspace.advance(1,0,scope,"Shared network");
        assertThrows(IllegalArgumentException.class,() -> workspace.advance(1,0,scope,"Overwrite response"));
        assertThrows(SecurityException.class,() -> other.advance(1,0,scope,"External response"));
        assertEquals("Shared network",workspace.responses(1).get(0).text());
        assertTrue(workspace.responses(1).get(0).feedback().contains("assessment boundary"));
        Entry action = new Entry(0,"remediation","REM","Repair","Planned fix","IT","","2024-01-10","Planned",null,
                null,null,null,null,0,null);
        workspace.save(1,action,List.of(scope),Map.of());
        assertEquals(1,workspace.overview(1).overdue());
    }

    @Test public void requiresIndependentVerificationOfTheCurrentPackageBeforeClosure() throws Exception {
        var owner = new ProjectReviews(ownerSession);
        var reviewer = new ProjectReviews(reviewerSession);
        var outsider = new ProjectReviews(outsiderSession);
        int finding = workspace.save(1,entry("finding","F-1","Open","Exception"),List.of(),Map.of());
        assertThrows(IllegalArgumentException.class,() -> owner.changeClosure(1,finding,true,"Premature"));
        assertThrows(IllegalArgumentException.class,() -> owner.request(1,finding,"record-reviewer"));
        Entry action = new Entry(0,"remediation","ACT","Fix","Implemented fix","IT","","2024-01-10","Implemented",null,
                null,null,null,null,0,null);
        int actionId = workspace.save(1,action,List.of(finding),Map.of());
        assertThrows(IllegalArgumentException.class,() -> owner.request(1,finding,"record-reviewer"));
        int evidence = workspace.save(1,entry("evidence","E-1","Collected","Change evidence"),
                List.of(actionId),Map.of());
        owner.request(1,finding,"record-reviewer");
        int first = reviewer.inbox().get(0).id();
        assertThrows(SecurityException.class,outsider::inbox);
        assertThrows(SecurityException.class,() -> new StructuredWorkspace(reviewerSession).detail(1,finding));
        assertThrows(SecurityException.class,() -> owner.decide(first,"Verified","Self-review"));
        assertThrows(SecurityException.class,() -> outsider.decide(first,"Verified","Wrong reviewer"));
        reviewer.decide(first,"Verified","Initial review");
        var record = workspace.detail(1,evidence).entry();
        Entry changed = new Entry(evidence,record.kind(),record.reference(),record.title(),"Revised evidence",
                record.owner(),record.requirement(),record.due(),record.status(),null,null,null,null,null,record.revision(),null);
        workspace.save(1,changed,List.of(actionId),Map.of());
        assertThrows(IllegalArgumentException.class,() -> owner.changeClosure(1,finding,true,"Stale approval"));
        owner.request(1,finding,"record-reviewer");
        int second = reviewer.inbox().get(0).id();
        reviewer.decide(second,"Verified","Revised evidence reviewed");
        owner.changeClosure(1,finding,true,"Verified package");
        assertEquals("Closed",workspace.detail(1,finding).entry().status());
        assertEquals(0,workspace.overview(1).openFindings());
        owner.changeClosure(1,finding,false,"New exception reported");
        assertEquals("Reopened",workspace.detail(1,finding).entry().status());
        assertThrows(IllegalArgumentException.class,() -> owner.changeClosure(1,finding,true,"Old review"));
    }

    @Test public void allAdditionalScenarioDefinitionsPersistAndRequireLinkedDeliverables() throws Exception {
        var projects = new GrcProjectService(ownerSession,true);
        int project = 2;
        for (var scenario : WorkspaceScenario.LIBRARY.subList(1,WorkspaceScenario.LIBRARY.size())) {
            final int id=project;
            if (id>2) assertTrue(projects.createProject(scenario.title(),"Fictional","Learning").contains("success"));
            workspace.selectScenario(id,scenario.key());
            assertEquals(scenario.key(),new StructuredWorkspace(ownerSession).scenario(id).key());
            int previous=0;
            for (int i=0;i<scenario.stages().size();i++) {
                var stage=scenario.stages().get(i);
                String status=StructuredWorkspace.statuses(stage.register()).get(1);
                int record=workspace.save(id,entry(stage.register(),"STAGE-"+i,status,stage.document()),
                        previous==0 ? List.of() : List.of(previous),Map.of());
                workspace.advance(id,i,record,stage.principle());
                previous=record;
            }
            assertEquals(3,new StructuredWorkspace(ownerSession).responses(id).size());
            assertThrows(IllegalArgumentException.class,() -> workspace.selectScenario(id,WorkspaceScenario.KEY));
            project++;
        }
    }

    @Test public void paginatesARealisticLargeWorkspace() throws Exception {
        long start=System.nanoTime();
        int previous=0;
        Map<String,Integer> volumes=Map.of("risk",100,"control",200,"evidence",300,"finding",100,"remediation",200);
        for (var volume : volumes.entrySet()) {
            for (int i=0;i<volume.getValue();i++) {
                String status=volume.getKey().equals("remediation") ? "Draft" : StructuredWorkspace.statuses(volume.getKey()).get(1);
                previous=workspace.save(1,entry(volume.getKey(),volume.getKey()+"-"+i,status,"Assessment detail. ".repeat(160)),
                        previous==0 ? List.of() : List.of(previous),Map.of());
            }
        }
        assertEquals(volumes,workspace.overview(1).totals());
        assertEquals(25,workspace.list(1,"evidence","","",275).size());
        assertEquals(1,workspace.detail(1,900).links().size());
        assertEquals(25,workspace.history(1,875).size());
        System.out.printf("900-record service fixture with links and history: %.2f seconds%n",(System.nanoTime()-start)/1e9);
    }

    @Test public void dashboardAndCsvOnlyExposeOwnedRecordsAndEscapeSpreadsheetFormulas() throws Exception {
        workspace.save(1,entry("finding","EX-1","Open","=2+2"),List.of(),Map.of());
        workspace.save(1,entry("evidence","REQ-1","Requested","Request sample"),List.of(),Map.of());
        assertEquals(1,workspace.dashboard().openFindings());
        assertEquals(1,workspace.dashboard().evidenceRequests());
        assertEquals(0,other.dashboard().openFindings());
        var output=new java.io.StringWriter();
        workspace.exportCsv(1,"finding",output);
        assertTrue(output.toString().contains("\"'=2+2\""));
        assertTrue(output.toString().contains("EX-1"));
        assertFalse(output.toString().contains("REQ-1"));
        assertThrows(SecurityException.class,() -> other.exportCsv(1,"finding",new java.io.StringWriter()));
    }

    @Test public void evidenceAndSnapshotsRemainPrivateAndImmutableAcrossArchiveAndRestore() throws Exception {
        int evidence=workspace.save(1,entry("evidence","FILE-1","Collected","Reference"),List.of(),Map.of());
        var owner=new ProjectDocuments(ownerSession);
        var outsider=new ProjectDocuments(outsiderSession);
        byte[] document="Evidence data".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class,() -> owner.attach(1,evidence,"../escape.txt","",document));
        assertThrows(IllegalArgumentException.class,() -> owner.attach(1,evidence,"mismatch.png","",document));
        owner.attach(1,evidence,"evidence.txt","2025-12-01",document);
        var metadata=owner.evidence(1,evidence).get(0);
        assertEquals(64,metadata.digest().length());
        assertEquals("2025-12-01",metadata.expiry());
        assertArrayEquals(document,owner.file(1,metadata.id()).bytes());
        assertThrows(SecurityException.class,() -> outsider.file(1,metadata.id()));
        assertThrows(SecurityException.class,() -> owner.file(2,metadata.id()));
        owner.review(1,metadata.id(),"Rejected","Outdated");
        owner.review(1,metadata.id(),"Accepted","Historical context");
        assertEquals(2,owner.reviews(1,metadata.id()).size());
        assertEquals("Accepted",owner.evidence(1,evidence).get(0).verdict());
        byte[] pdf="%PDF-test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        owner.snapshot(1,pdf);
        int snapshot=owner.snapshots(1).get(0).id();
        var lifecycle=new ProjectLifecycle(ownerSession);
        lifecycle.change(1,true,"File the completed assessment");
        assertThrows(IllegalArgumentException.class,() -> owner.attach(1,evidence,"other.txt","",document));
        assertThrows(IllegalArgumentException.class,() -> workspace.save(1,entry("finding","NO","Open","Archived"),List.of(),Map.of()));
        assertArrayEquals(pdf,owner.snapshot(1,snapshot).bytes());
        assertThrows(SecurityException.class,() -> outsider.snapshot(1,snapshot));
        lifecycle.change(1,false,"Continue testing");
        owner.attach(1,evidence,"second.txt","",document);
        assertEquals(2,lifecycle.history(1).size());
        assertEquals(2,owner.evidence(1,evidence).size());
    }

    @Test public void assignmentReplacesAccessAndRetainsProgressAndEscalationHistory() throws Exception {
        WebAccountProvisioning.createEmployee(ownerSession,"Operations A","ops-first",PASSWORD.toCharArray(),"IT_OPERATIONS_MANAGER");
        WebAccountProvisioning.createEmployee(ownerSession,"Operations B","ops-second",PASSWORD.toCharArray(),"IT_OPERATIONS_MANAGER");
        var first=new ProjectAssignments(login("ops-first"));
        var second=new ProjectAssignments(login("ops-second"));
        var owner=new ProjectAssignments(ownerSession);
        int action=workspace.save(1,new Entry(0,"remediation","ACT","Action","Implementation plan","IT","","2024-01-01",
                "Planned",null,null,null,null,null,0,null),List.of(),Map.of());
        owner.assign(1,action,"ops-first","Assign delivery");
        first.update(1,action,"Progress","Work started");
        owner.update(1,action,"Escalated","Overdue");
        owner.assign(1,action,"ops-second","Handoff");
        assertTrue(first.assignments(0).isEmpty());
        assertThrows(SecurityException.class,() -> first.update(1,action,"Progress","Expired assignment"));
        assertEquals(1,second.assignments(0).size());
        assertEquals(4,owner.history(1).size());
    }

    @Test public void onlyNamedCroCanAcceptCurrentResidualRiskWithConditions() throws Exception {
        WebAccountProvisioning.createEmployee(ownerSession,"Chief Risk Officer","risk-cro",PASSWORD.toCharArray(),"CRO");
        var owner=new ProjectRiskAcceptance(ownerSession);
        var cro=new ProjectRiskAcceptance(login("risk-cro"));
        int risk=workspace.save(1,new Entry(0,"risk","RISK-1","Risk","Residual uncertainty","IT","",null,
                "Open","High",4,5,2,3,0,null),List.of(),Map.of());
        owner.request(1,risk,"risk-cro","Accept while monitoring compensating controls");
        int request=cro.list(0).get(0).id();
        String review=java.time.LocalDate.now().plusDays(1).toString();
        assertThrows(SecurityException.class,() -> owner.decide(request,"Accepted","Reasons","Conditions",review));
        assertThrows(IllegalArgumentException.class,() -> cro.decide(request,"Accepted","Reasons","",review));
        cro.decide(request,"Accepted","Within appetite","Monitor incidents daily",review);
        assertEquals("Accepted",owner.list(1).get(0).status());
        var initial=workspace.detail(1,risk).entry();
        workspace.save(1,new Entry(risk,"risk","RISK-1",initial.title(),"Revised impact","IT","",null,
                "Open","High",4,5,3,3,initial.revision(),null),List.of(),Map.of());
        assertEquals("Superseded by risk edit",owner.list(1).get(0).status());
    }

    @Test public void specialisedRecordsStayLinkedAndAppearInOwnerExports() throws Exception {
        Entry vendor=new Entry(0,"vendor","V-1","Payment processor","Fictional settlement provider","IT","","2027-03-01",
                "Monitoring","High",3,4,2,3,0,null);
        int supplier=workspace.save(1,vendor,List.of(),Map.of("services","Settlement"));
        int system=workspace.save(1,entry("ai","AI-1","Assessment","Fictional model"),List.of(supplier),Map.of("fairness_assessment","Review cohorts"));
        int objective=workspace.save(1,entry("objective","OBJ","Active","Reduce errors"),List.of(),Map.of());
        int requirement=workspace.save(1,entry("requirement","REQ","Proposed","Require sign-off"),List.of(objective),Map.of("priority","High"));
        int test=workspace.save(1,entry("uat","UAT","Passed","Demonstrated sign-off"),List.of(requirement),Map.of());
        assertEquals("vendor",workspace.detail(1,system).links().get(0).kind());
        assertEquals(test,workspace.detail(1,requirement).backlinks().get(0).id());
        assertTrue(workspace.list(1,"scope","","",0).isEmpty());
        assertEquals(1,workspace.list(1,"vendor","Payment","Monitoring",0).size());
        assertEquals(Integer.valueOf(6),workspace.detail(1,supplier).entry().residualScore());
        assertThrows(SecurityException.class,() -> other.list(1,"ai","","",0));
        var csv=new java.io.StringWriter();
        workspace.exportCsv(1,"vendor",csv);
        assertTrue(csv.toString().contains("Payment processor"));
    }

    @Test public void completedScenarioCanBeRepeatedWithImmutableHistory() throws Exception {
        String key="UDB-BA-001-v1";
        workspace.selectScenario(1,key);
        assertThrows(IllegalArgumentException.class,() -> workspace.reattempt(1));
        int scope=workspace.save(1,entry("scope","S1","Active","Earlier scope"),List.of(),Map.of());
        int control=workspace.save(1,entry("control","C1","Active","Earlier control"),List.of(scope),Map.of());
        int test=workspace.save(1,entry("assessment","T1","Inconclusive","Earlier test"),List.of(control),Map.of());
        workspace.advance(1,0,scope,"First reasoning");
        workspace.advance(1,1,control,"Control reasoning");
        workspace.advance(1,2,test,"Test reasoning");
        workspace.reattempt(1);
        assertEquals(3,workspace.attempts(1).size());
        assertEquals("First reasoning",workspace.attempts(1).get(0).response());
        assertTrue(workspace.attempts(1).get(0).snapshot().contains("Earlier scope"));
        assertTrue(workspace.responses(1).isEmpty());
        workspace.advance(1,0,scope,"Second reasoning");
        assertEquals("Second reasoning",workspace.responses(1).get(0).text());
        assertEquals("First reasoning",workspace.attempts(1).get(0).response());
        assertThrows(SecurityException.class,() -> other.attempts(1));
    }

    @Test public void pendingReviewerCanOnlyDownloadExplicitlyDelegatedFiles() throws Exception {
        int finding=workspace.save(1,entry("finding","F-REVIEW","Open","Material exception"),List.of(),Map.of());
        int action=workspace.save(1,new Entry(0,"remediation","ACTION","Fix","Completed fix","IT","","2026-01-01",
                "Implemented",null,null,null,null,null,0,null),List.of(finding),Map.of());
        int evidence=workspace.save(1,entry("evidence","E-REVIEW","Collected","Relevant evidence"),List.of(action),Map.of());
        int unrelated=workspace.save(1,entry("evidence","E-OTHER","Collected","Unrelated"),List.of(),Map.of());
        var documents=new ProjectDocuments(ownerSession);
        byte[] content="Review only this file".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        documents.attach(1,evidence,"relevant.txt","",content);
        documents.attach(1,unrelated,"private.txt","",content);
        var owner=new ProjectReviews(ownerSession);
        var reviewer=new ProjectReviews(reviewerSession);
        owner.request(1,finding,"record-reviewer");
        int review=reviewer.inbox().get(0).id();
        int file=documents.evidence(1,evidence).get(0).id();
        int otherFile=documents.evidence(1,unrelated).get(0).id();
        assertEquals(1,reviewer.files(review).size());
        assertArrayEquals(content,reviewer.file(review,file).bytes());
        assertThrows(SecurityException.class,() -> reviewer.file(review,otherFile));
        assertThrows(SecurityException.class,() -> new ProjectReviews(outsiderSession).file(review,file));
        owner.withdraw(1,review,"Withdraw grant");
        assertThrows(SecurityException.class,() -> reviewer.file(review,file));
    }

    private static Entry entry(String kind,String reference,String status,String narrative) {
        return new Entry(0,kind,reference,reference,narrative,"","",null,status,null,null,null,null,null,0,null);
    }

    private static SessionManager login(String user) {
        var session = new SessionManager();
        assertTrue(session.login(user,PASSWORD.toCharArray()));
        return session;
    }
}
