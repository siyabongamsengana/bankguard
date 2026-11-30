package com.bankguard;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SecuritySetup;
import com.bankguard.security.SessionManager;
import com.bankguard.service.GrcProjectService;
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

    @Before public void prepare() throws Exception {
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + directory.newFile("structured.db"));
        assertTrue(new DatabaseManager().createTables());
        assertTrue(new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();
        WebAccountProvisioning.firstAdministrator("Owner", "record-owner", PASSWORD.toCharArray());
        var session = login("record-owner");
        WebAccountProvisioning.createEmployee(session,"Auditor","record-auditor",PASSWORD.toCharArray(),"INTERNAL_AUDITOR");
        var projects = new GrcProjectService(session,true);
        assertTrue(projects.createProject("Structured", "Demo", "PCI DSS").contains("success"));
        assertTrue(projects.createProject("Second project", "Demo", "PCI DSS").contains("success"));
        workspace = new StructuredWorkspace(session);
        other = new StructuredWorkspace(login("record-auditor"));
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

    private static Entry entry(String kind,String reference,String status,String narrative) {
        return new Entry(0,kind,reference,reference,narrative,"","",null,status,null,null,null,null,null,0,null);
    }

    private static SessionManager login(String user) {
        var session = new SessionManager();
        assertTrue(session.login(user,PASSWORD.toCharArray()));
        return session;
    }
}
