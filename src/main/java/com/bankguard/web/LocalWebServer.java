package com.bankguard.web;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SecuredGrcActions;
import com.bankguard.security.SessionManager;
import com.bankguard.security.SecurityRole;
import com.bankguard.repository.ProjectWorkRepository;
import com.bankguard.repository.ProjectWorkRepository.Work;
import com.bankguard.service.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/**
 * A loopback-only browser interface. No authentication or data changes are
 * trusted merely because a page/form is visible: every operation is checked
 * again by BankGuard's existing Java authorisation and service layer.
 */
public final class LocalWebServer {
    private static final String COOKIE = "bankguard_web_session";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_FORM_BYTES = 1024 * 1024;
    private final HttpServer server;
    private final ExecutorService executor;
    private final Map<String, BrowserSession> sessions = new ConcurrentHashMap<>();
    private final String setupCsrf = token();
    private record BrowserSession(SessionManager manager, String csrf) { }

    private static final String[] PAGES = {"overview", "cro", "risks", "controls", "assessments", "evidence", "findings", "remediation", "reviews", "projects", "audit", "people", "portfolio", "learning"};

    public LocalWebServer(InetSocketAddress address) throws IOException {
        if (address.getAddress() == null || !address.getAddress().isLoopbackAddress())
            throw new IllegalArgumentException("BankGuard Web must bind to 127.0.0.1");
        server = HttpServer.create(address, 0);
        server.createContext("/", this::handle);
        executor = Executors.newFixedThreadPool(8);
        server.setExecutor(executor);
    }
    public void start() { server.start(); }
    public int port() { return server.getAddress().getPort(); }
    public void stop() { server.stop(0); executor.shutdownNow(); }

    private void handle(HttpExchange e) throws IOException {
        try {
            String host = e.getRequestHeaders().getFirst("Host");
            String address = e.getLocalAddress().getHostString();
            if (address.contains(":")) address = "[" + address + "]";
            if (!(address.equals(host) || (address + ":" + e.getLocalAddress().getPort()).equals(host))) {
                respond(e, 400, "text/plain", "Open BankGuard using its loopback address.");
                return;
            }
            e.getResponseHeaders().set("Cache-Control", "no-store");
            e.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            e.getResponseHeaders().set("X-Frame-Options", "DENY");
            e.getResponseHeaders().set("Referrer-Policy", "same-origin");
            e.getResponseHeaders().set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
            e.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'; img-src 'self'; script-src 'self'; style-src 'self'; form-action 'self'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'");
            String path = e.getRequestURI().getPath();
            String method = e.getRequestMethod();
            if ("GET".equals(method) && path.equals("/assets/app.css")) { asset(e, "web/app.css", "text/css; charset=UTF-8"); return; }
            if ("GET".equals(method) && path.equals("/assets/app.js")) { asset(e, "web/app.js", "text/javascript; charset=UTF-8"); return; }
            if ("GET".equals(method) && path.equals("/assets/brand.jpg")) { asset(e, "web/bankguard-brand.jpg", "image/jpeg"); return; }
            if ("GET".equals(method) && path.equals("/assets/shield.png")) { asset(e, "web/shield-icon.png", "image/png"); return; }
            if ("GET".equals(method) && path.equals("/health")) { respond(e, 200, "text/plain; charset=UTF-8", "BankGuard local web is running"); return; }
            if ("GET".equals(method) && path.equals("/showcase")) { html(e,200,showcase()); return; }
            // One-time setup is available only until an administrator exists.
            boolean setupNeeded = WebAccountProvisioning.needsInitialSetup();
            if (setupNeeded) {
                if ("GET".equals(method) && path.equals("/setup")) {html(e,200,setupPage(null));return;}
                if ("POST".equals(method) && path.equals("/setup")) {setup(e);return;}
                redirect(e,"/setup");return;
            }
            if (path.equals("/setup")) { redirect(e,"/login"); return; }
            BrowserSession session = session(e);
            if ("GET".equals(method) && path.equals("/")) { redirect(e, session == null ? "/login" : "/workspace/overview"); return; }
            if ("GET".equals(method) && path.equals("/login")) { if (session != null) redirect(e, "/workspace/overview"); else html(e, 200, loginPage(false)); return; }
            if ("POST".equals(method) && path.equals("/login")) { login(e); return; }
            if ("POST".equals(method) && path.equals("/logout")) { logout(e, session); return; }
            // The export query requires project ownership.
            if ("GET".equals(method) && path.equals("/exports/project.pdf")) {
                if (session == null) { redirect(e, "/login"); return; }
                downloadProjectPdf(e, session);
                return;
            }
            if (path.equals("/exports/register.csv") && "GET".equals(method)) {
                if (session == null) { redirect(e,"/login"); return; }
                String raw=e.getRequestURI().getRawQuery();
                var query=parseForm(raw==null ? "" : raw);
                int project=StructuredWorkspacePage.number(query,"id",0);
                String kind=query.getOrDefault("kind","");
                if (!StructuredWorkspace.REGISTERS.contains(kind)) throw new IllegalArgumentException("Choose a register.");
                var service=new StructuredWorkspace(session.manager());
                service.authorize(project);
                e.getResponseHeaders().set("Content-Type","text/csv; charset=UTF-8");
                e.getResponseHeaders().set("Content-Disposition","attachment; filename=BankGuard-"+kind+".csv");
                e.sendResponseHeaders(200,0);
                try (var writer=new java.io.OutputStreamWriter(e.getResponseBody(),StandardCharsets.UTF_8)) {
                    service.exportCsv(project,kind,writer);
                }
                return;
            }
            if (path.equals("/project-risk-acceptance") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e,"/login"); return; }
                projectRiskAcceptance(e,session,"POST".equals(method));
                return;
            }
            if (path.equals("/project-actions") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e,"/login"); return; }
                projectActions(e,session,"POST".equals(method));
                return;
            }
            if (path.equals("/project-lifecycle") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e,"/login"); return; }
                projectLifecycle(e,session,"POST".equals(method));
                return;
            }
            if (path.equals("/project-document") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e,"/login"); return; }
                projectDocument(e,session,"POST".equals(method));
                return;
            }
            if (path.equals("/project-evidence-upload") && "POST".equals(method)) {
                if (session == null || !sameOrigin(e)
                        || !session.csrf().equals(e.getRequestHeaders().getFirst("X-BankGuard-CSRF"))) {
                    throw new SecurityException("Invalid upload token");
                }
                var fields=parseForm(e.getRequestURI().getRawQuery()==null ? "" : e.getRequestURI().getRawQuery());
                int project=StructuredWorkspacePage.number(fields,"id",0);
                new StructuredWorkspace(session.manager()).authorize(project);
                if (!"application/octet-stream".equals(e.getRequestHeaders().getFirst("Content-Type"))) {
                    throw new IllegalArgumentException("Unsupported upload type.");
                }
                byte[] bytes=e.getRequestBody().readNBytes(ProjectDocuments.MAX_FILE_BYTES+1);
                try {
                    new ProjectDocuments(session.manager()).attach(project,StructuredWorkspacePage.number(fields,"evidence",0),
                            fields.getOrDefault("name",""),fields.getOrDefault("expiry",""),bytes);
                    respond(e,201,"text/plain; charset=UTF-8","Attachment saved.");
                } catch (IllegalArgumentException ex) {
                    respond(e,400,"text/plain; charset=UTF-8",ex.getMessage());
                }
                return;
            }
            if (path.equals("/review-evidence") && method.equals("GET")) {
                if (session==null) throw new SecurityException("Authentication required");
                String query=e.getRequestURI().getRawQuery();
                var fields=parseForm(query==null ? "" : query);
                int file=StructuredWorkspacePage.number(fields,"file",0);
                var download=new ProjectReviews(session.manager()).file(
                        StructuredWorkspacePage.number(fields,"review",0),file);
                sendDocument(e,"application/octet-stream","BankGuard-review-file-"+file+download.extension(),download.bytes());
                return;
            }
            if (path.equals("/project-review") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e, "/login"); return; }
                projectReview(e,session,"POST".equals(method));
                return;
            }
            if (path.equals("/project") && ("GET".equals(method) || "POST".equals(method))) {
                if (session == null) { redirect(e, "/login"); return; }
                structuredProject(e, session, "POST".equals(method));
                return;
            }
            if (path.startsWith("/workspace/") && "GET".equals(method)) {
                if (session == null) { redirect(e, "/login"); return; }
                String page = path.substring("/workspace/".length());
                if (!List.of(PAGES).contains(page)) { respond(e,404,"text/plain","Not found"); return; }
                workspace(e, session, page); return;
            }
            if (path.startsWith("/actions/") && "POST".equals(method)) {
                if (session == null) { respond(e,401,"text/plain","Session expired"); return; }
                action(e, session, path.substring("/actions/".length())); return;
            }
            respond(e, 404, "text/plain; charset=UTF-8", "Not found");
        } catch (SecurityException ex) {
            respond(e, 403, "text/plain; charset=UTF-8", "Access denied");
        } catch (IllegalArgumentException ex) {
            respond(e, 400, "text/plain; charset=UTF-8", "Invalid request");
        } catch (Exception ex) {
            // Browser users must never receive SQL details or stack traces.
            respond(e, 500, "text/plain; charset=UTF-8", "BankGuard could not process this request.");
        } finally { e.close(); }
    }

    private void projectRiskAcceptance(HttpExchange e,BrowserSession session,boolean save) throws IOException,SQLException {
        var identity=session.manager().currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        String query=e.getRequestURI().getRawQuery();
        var fields=save ? readForm(e) : parseForm(query==null ? "" : query);
        int project=StructuredWorkspacePage.number(fields,"id",0);
        var service=new ProjectRiskAcceptance(session.manager());
        String error=null;
        if (save) {
            if (!sameOrigin(e) || !session.csrf().equals(fields.get("csrf"))) throw new SecurityException("Invalid form token");
            int record=StructuredWorkspacePage.number(fields,"record",0);
            String reason=fields.getOrDefault("reason","");
            try {
                switch (fields.getOrDefault("operation","")) {
                    case "request" -> service.request(project,record,fields.getOrDefault("approver","").strip(),reason);
                    case "withdraw" -> service.withdraw(project,record,reason);
                    case "decide" -> service.decide(record,fields.getOrDefault("outcome",""),reason,
                            fields.getOrDefault("conditions",""),fields.getOrDefault("reviewOn",""));
                    default -> throw new IllegalArgumentException("Choose a risk acceptance action.");
                }
                redirect(e,"/project-risk-acceptance?id="+project);
                return;
            } catch (IllegalArgumentException ex) { error=ex.getMessage(); }
        }
        String body=ProjectRiskPage.render(service,project,session.csrf(),error);
        html(e,error==null ? 200 : 400,shell("projects",body,identity.username(),session.csrf(),
                new AuthorizationService(session.manager())));
    }

    private void projectActions(HttpExchange e,BrowserSession session,boolean save) throws IOException,SQLException {
        var identity=session.manager().currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        String query=e.getRequestURI().getRawQuery();
        var fields=save ? readForm(e) : parseForm(query==null ? "" : query);
        int context=StructuredWorkspacePage.number(fields,"context",0);
        var assignments=new ProjectAssignments(session.manager());
        String error=null;
        if (save) {
            if (!sameOrigin(e) || !session.csrf().equals(fields.get("csrf"))) throw new SecurityException("Invalid form token");
            int project=StructuredWorkspacePage.number(fields,"id",0);
            int record=StructuredWorkspacePage.number(fields,"record",0);
            String operation=fields.getOrDefault("operation","");
            String note=fields.getOrDefault("note","");
            try {
                if (operation.equals("Assigned")) assignments.assign(project,record,fields.getOrDefault("assignee","").strip(),note);
                else assignments.update(project,record,operation,note);
                redirect(e,"/project-actions?context="+context);
                return;
            } catch (IllegalArgumentException ex) { error=ex.getMessage(); }
        }
        String body=ProjectAssignmentPage.render(assignments,context,session.csrf(),error);
        html(e,error==null ? 200 : 400,shell("projects",body,identity.username(),session.csrf(),
                new AuthorizationService(session.manager())));
    }

    private void projectLifecycle(HttpExchange e,BrowserSession session,boolean save) throws IOException,SQLException {
        var identity=session.manager().currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        String query=e.getRequestURI().getRawQuery();
        var fields=save ? readForm(e) : parseForm(query==null ? "" : query);
        int project=StructuredWorkspacePage.number(fields,"id",0);
        var lifecycle=new ProjectLifecycle(session.manager());
        String error=null;
        if (save) {
            if (!sameOrigin(e) || !session.csrf().equals(fields.get("csrf"))) throw new SecurityException("Invalid form token");
            String operation=fields.getOrDefault("operation","");
            if (!List.of("archive","restore").contains(operation)) throw new IllegalArgumentException("Choose a lifecycle action.");
            try {
                lifecycle.change(project,operation.equals("archive"),fields.getOrDefault("reason",""));
                redirect(e,"/project-lifecycle?id="+project);
                return;
            } catch (IllegalArgumentException ex) { error=ex.getMessage(); }
        }
        String body=ProjectLifecyclePage.render(lifecycle,project,session.csrf(),error);
        html(e,error==null ? 200 : 400,shell("projects",body,identity.username(),session.csrf(),
                new AuthorizationService(session.manager())));
    }

    private void projectDocument(HttpExchange e,BrowserSession session,boolean save) throws IOException,SQLException {
        var identity=session.manager().currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        var fields=save ? readForm(e) : parseForm(e.getRequestURI().getRawQuery()==null ? "" : e.getRequestURI().getRawQuery());
        int project=StructuredWorkspacePage.number(fields,"id",0);
        int evidence=StructuredWorkspacePage.number(fields,"evidence",0);
        var documents=new ProjectDocuments(session.manager());
        var workspace=new StructuredWorkspace(session.manager());
        workspace.authorize(project);
        if (save) {
            if (!sameOrigin(e) || !session.csrf().equals(fields.get("csrf"))) throw new SecurityException("Invalid form token");
            switch (fields.getOrDefault("operation","")) {
                case "snapshot" -> documents.snapshot(project,projectPdf(session,identity,project));
                case "review" -> documents.review(project,StructuredWorkspacePage.number(fields,"file",0),
                        fields.getOrDefault("verdict",""),fields.getOrDefault("reason",""));
                default -> throw new IllegalArgumentException("Choose a document action");
            }
            redirect(e,"/project-document?id="+project+"&evidence="+evidence);
            return;
        }
        if (fields.containsKey("file")) {
            int id=StructuredWorkspacePage.number(fields,"file",0);
            var file=documents.file(project,id);
            sendDocument(e,"application/octet-stream","BankGuard-evidence-"+id+file.extension(),file.bytes());
            return;
        }
        if (fields.containsKey("snapshot")) {
            int id=StructuredWorkspacePage.number(fields,"snapshot",0);
            sendDocument(e,"application/pdf","BankGuard-snapshot-"+id+".pdf",documents.snapshot(project,id).bytes());
            return;
        }
        if (evidence!=0 && !workspace.detail(project,evidence).entry().kind().equals("evidence")) {
            throw new IllegalArgumentException("Choose an evidence record.");
        }
        html(e,200,shell("projects",ProjectDocumentPage.render(documents,project,evidence,session.csrf()),
                identity.username(),session.csrf(),new AuthorizationService(session.manager())));
    }

    private void projectReview(HttpExchange exchange,BrowserSession session,boolean save)
            throws IOException,SQLException {
        var identity=session.manager().currentIdentity();
        if (identity==null) throw new SecurityException("Authentication required");
        String rawQuery=exchange.getRequestURI().getRawQuery();
        var fields=save ? readForm(exchange) : parseForm(rawQuery==null ? "" : rawQuery);
        if (save && (!sameOrigin(exchange) || !session.csrf().equals(fields.get("csrf")))) {
            throw new SecurityException("Invalid form token");
        }
        int project=StructuredWorkspacePage.number(fields,"id",0);
        var reviews=new ProjectReviews(session.manager());
        String error=null;
        if (save) {
            try {
                ProjectReviewPage.apply(reviews,fields,project);
                redirect(exchange,"/project-review?id="+project+"&saved=yes");
                return;
            } catch (IllegalArgumentException ex) {
                error=ex instanceof NumberFormatException ? "Enter a valid record ID." : ex.getMessage();
            }
        }
        String body=ProjectReviewPage.render(reviews,project,session.csrf(),error,"yes".equals(fields.get("saved")));
        html(exchange,error==null ? 200 : 400,shell("projects",body,identity.username(),session.csrf(),
                new AuthorizationService(session.manager())));
    }

    private void structuredProject(HttpExchange exchange, BrowserSession session, boolean save)
            throws IOException, SQLException {
        SessionManager.Identity identity = session.manager().currentIdentity();
        if (identity == null) throw new SecurityException("Authentication required");
        var workspace = new StructuredWorkspace(session.manager());
        String rawQuery = exchange.getRequestURI().getRawQuery();
        var fields = save ? readForm(exchange) : parseForm(rawQuery == null ? "" : rawQuery);
        if (save && (!sameOrigin(exchange) || !session.csrf().equals(fields.get("csrf")))) {
            throw new SecurityException("Invalid form token");
        }
        int project = StructuredWorkspacePage.number(fields,"id",0);
        String tab = fields.getOrDefault("tab","overview");
        if (save) {
            try {
                int record = StructuredWorkspacePage.number(fields,"record",0);
                if (tab.equals("simulation")) {
                    if ("yes".equals(fields.get("reattempt"))) {
                        workspace.reattempt(project);
                    } else if (fields.containsKey("scenario")) {
                        workspace.selectScenario(project,fields.get("scenario"));
                    } else {
                        workspace.advance(project, StructuredWorkspacePage.number(fields,"stage",-1),
                                record, fields.getOrDefault("response","").strip());
                    }
                } else {
                    record = workspace.save(project, StructuredWorkspacePage.readEntry(fields), StructuredWorkspacePage.readLinks(fields),
                            StructuredWorkspacePage.readDetails(fields,tab));
                }
                redirect(exchange,"/project?id="+project+"&tab="+tab+"&saved=yes"+
                        (tab.equals("simulation") ? "" : "&record="+record));
                return;
            } catch (IllegalArgumentException ex) {
                workspace.authorize(project);
                String message = ex instanceof NumberFormatException ? "Enter valid record IDs and scores." : ex.getMessage();
                html(exchange,400,shell("projects","<section class='surface project-panel'><h1>Record was not saved</h1>"
                        +"<p role='alert'>"+esc(message)+"</p><p>Use your browser's Back button to correct the form.</p>"
                        +"<a href='/project?id="+project+"'>Return to project</a></section>",
                        identity.username(),session.csrf(),new AuthorizationService(session.manager())));
                return;
            }
        }
        String body = StructuredWorkspacePage.render(workspace,project,fields,session.csrf(),null);
        html(exchange,200,shell("projects",body,identity.username(),session.csrf(),new AuthorizationService(session.manager())));
    }

    private void downloadProjectPdf(HttpExchange e, BrowserSession session) throws IOException {
        SessionManager.Identity identity = session.manager().currentIdentity();
        if (identity == null) throw new SecurityException("Authentication required");
        Map<String,String> query = parseForm(
                e.getRequestURI().getRawQuery() == null ? "" : e.getRequestURI().getRawQuery());
        int projectId;
        try {
            projectId = Integer.parseInt(query.getOrDefault("id", ""));
            if (projectId < 1) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            respond(e,400,"text/plain; charset=UTF-8","Invalid project reference");
            return;
        }
        try {
            byte[] pdf=projectPdf(session,identity,projectId);
            if (pdf==null) {
                respond(e,404,"text/plain; charset=UTF-8","Project not found");
                return;
            }
            sendDocument(e,"application/pdf","BankGuard-Project-"+projectId+".pdf",pdf);
        } catch (SQLException ex) {
            respond(e,500,"text/plain; charset=UTF-8","Unable to retrieve project report");
        }
    }

    private byte[] projectPdf(BrowserSession session, SessionManager.Identity identity,int projectId)
            throws SQLException,IOException {
        try (Connection db=DatabaseManager.connect()) {
            db.setAutoCommit(false);
            var project=ProjectPdfExporter.load(db,projectId,identity.accountId());
            if (project==null) return null;
            var work=new ProjectWorkRepository().find(db,identity.accountId(),projectId);
            var structured=new StructuredWorkspace(session.manager()).report(db,projectId);
            db.rollback();
            return ProjectPdfExporter.export(project,identity.username(),work,structured);
        }
    }

    private static void sendDocument(HttpExchange e,String type,String name,byte[] bytes) throws IOException {
        e.getResponseHeaders().set("Content-Type",type);
        e.getResponseHeaders().set("Content-Disposition","attachment; filename="+name);
        e.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        e.sendResponseHeaders(200,bytes.length);
        try (var out=e.getResponseBody()) { out.write(bytes); }
    }

    private void login(HttpExchange e) throws IOException {
        if (!sameOrigin(e)) { respond(e,403,"text/plain","Forbidden"); return; }
        Map<String,String> form = readForm(e);
        if (!setupCsrf.equals(form.get("csrf"))) {
            respond(e, 403, "text/plain", "Invalid sign-in request");
            return;
        }
        String username = form.getOrDefault("username", "");
        char[] password = form.getOrDefault("password", "").toCharArray();
        SessionManager manager = new SessionManager();
        boolean allowed;
        try { allowed = manager.login(username, password); }
        finally { Arrays.fill(password, '\0'); }
        if (!allowed) { html(e, 401, loginPage(true)); return; }
        String token = token();
        String previousToken = cookie(e);
        if (previousToken != null) {
            BrowserSession previous = sessions.remove(previousToken);
            if (previous != null) previous.manager().logout();
        }
        sessions.put(token, new BrowserSession(manager, token()));
        e.getResponseHeaders().add("Set-Cookie", COOKIE + "=" + token + "; HttpOnly; SameSite=Strict; Path=/");
        redirect(e, "/workspace/overview");
    }

    private void logout(HttpExchange e, BrowserSession s) throws IOException {
        if (!sameOrigin(e)) { respond(e,403,"text/plain","Forbidden"); return; }
        Map<String,String> form = readForm(e);
        if (s == null || !s.csrf().equals(form.get("csrf"))) { respond(e,403,"text/plain","Forbidden"); return; }
        String existing = cookie(e);
        if (existing != null) sessions.remove(existing);
        s.manager().logout();
        e.getResponseHeaders().add("Set-Cookie",COOKIE+"=; Max-Age=0; HttpOnly; SameSite=Strict; Path=/");
        redirect(e,"/login");
    }

    private void action(HttpExchange e, BrowserSession s, String action) throws IOException {
        if (!sameOrigin(e)) { respond(e, 403, "text/plain", "Forbidden"); return; }
        Map<String,String> f = readForm(e);
        if (!s.csrf().equals(f.get("csrf"))) { respond(e,403,"text/plain","Invalid security token"); return; }
        AuthorizationService auth = new AuthorizationService(s.manager());
        String feedback;
        String page;
        // Each service checks the account's current role and all workflow rules again.
        try {
            switch (action) {
                case "risk" -> {
                    auth.requirePermission(Permission.REGISTER_RISK);
                    feedback = new RiskService(s.manager()).registerRisk(v(f,"title"),v(f,"description"),n(f,"likelihood"),n(f,"impact"),n(f,"owner"));
                    page="risks";
                }
                case "control" -> {
                    auth.requirePermission(Permission.RECORD_ASSESSMENT);
                    feedback = new ControlService(s.manager()).registerControl(n(f,"risk"),v(f,"name"),v(f,"objective"),v(f,"type"),n(f,"owner"),v(f,"frequency"));
                    page="controls";
                }
                case "assessment" -> {
                    auth.requirePermission(Permission.RECORD_ASSESSMENT);
                    feedback = new SecuredGrcActions(s.manager()).recordControlAssessment(n(f,"control"),v(f,"procedure"),v(f,"period"),v(f,"results"),v(f,"conclusion"));
                    page="assessments";
                }
                case "evidence" -> {
                    auth.requirePermission(Permission.REGISTER_EVIDENCE);
                    feedback = new EvidenceService(s.manager()).registerEvidence(n(f,"test"),v(f,"name"),v(f,"source"),v(f,"description"),v(f,"reference"));
                    page="evidence";
                }
                case "finding" -> {
                    auth.requirePermission(Permission.RECORD_ASSESSMENT);
                    feedback = new FindingService(s.manager()).registerFinding(n(f,"test"),v(f,"title"),v(f,"description"),v(f,"severity"),n(f,"owner"),v(f,"due"));
                    page="findings";
                }
                case "remediation" -> {
                    auth.requirePermission(Permission.MANAGE_REMEDIATION);
                    feedback = new RemediationActionService(s.manager()).registerAction(n(f,"finding"),v(f,"description"),n(f,"assignee"),v(f,"due"));
                    page="remediation";
                }
                case "complete" -> {
                    auth.requirePermission(Permission.MANAGE_REMEDIATION);
                    feedback = new SecuredGrcActions(s.manager()).completeRemediation(n(f,"action"),v(f,"reference"));
                    page="remediation";
                }
                case "review" -> {
                    auth.requirePermission(Permission.REVIEW_ASSESSMENT);
                    feedback = new SecuredGrcActions(s.manager()).reviewAssessment(n(f,"test"),v(f,"decision"),v(f,"evidence"),v(f,"notes"));
                    page="reviews";
                }
                case "verify" -> {
                    auth.requirePermission(Permission.VERIFY_REMEDIATION);
                    feedback = new SecuredGrcActions(s.manager()).verifyRemediation(n(f,"finding"),v(f,"decision"),v(f,"evidence"),v(f,"notes"));
                    page="reviews";
                }
                case "close" -> {
                    auth.requirePermission(Permission.CLOSE_FINDING);
                    feedback = new SecuredGrcActions(s.manager()).closeFinding(n(f,"finding"),v(f,"notes"));
                    page="findings";
                }
                case "task-status" -> {
                    feedback = new ProjectTaskService(s.manager(), true).changeTaskStatus(n(f,"project"),n(f,"task"),v(f,"status"));
                    page="projects";
                }
                case "employee" -> {
                    auth.requirePermission(Permission.MANAGE_ACCOUNTS);
                    char[] secret = v(f,"password").toCharArray();
                    try {
                        WebAccountProvisioning.createEmployee(s.manager(),v(f,"name"),v(f,"username"),secret,v(f,"role"));
                        feedback="Employee account created successfully.";
                    } catch (SQLException | IllegalArgumentException ex) {
                        feedback="Employee account could not be created. Check the username and employee details.";
                    } finally {Arrays.fill(secret,'\0');}
                    page="people";
                }
                case "assign-role", "disable-account", "unlock-account", "reset-password" -> {
                    auth.requirePermission(Permission.MANAGE_ACCOUNTS);
                    var admin = new AccountAdminService(s.manager());
                    int accountId = n(f, "account");
                    feedback = switch (action) {
                        case "assign-role" -> {
                            try {
                                yield admin.assignRole(accountId, SecurityRole.valueOf(v(f,"role")));
                            } catch (IllegalArgumentException ex) {
                                yield "Choose an available role.";
                            }
                        }
                        case "disable-account" -> admin.disableAccount(accountId);
                        case "unlock-account" -> admin.unlockAccount(accountId);
                        default -> {
                            char[] password = f.getOrDefault("password", "").toCharArray();
                            try {
                                yield password.length > 1024 ? "Password exceeds 1024 characters."
                                        : admin.resetPassword(accountId, password);
                            } finally {
                                Arrays.fill(password, '\0');
                            }
                        }
                    };
                    page = "people";
                }
                case "project" -> {
                    feedback = new GrcProjectService(s.manager(), true).createProject(v(f,"name"), v(f,"description"), v(f,"category"));
                    page="projects";
                }
                case "project-share", "project-unshare" -> {
                    feedback = new GrcProjectService(s.manager(), true).changeSharing(
                            n(f,"project"), v(f,"username"), action.equals("project-share"));
                    page = "projects";
                }
                case "project-update" -> {
                    var work = new Work(v(f,"objectives"),
                            v(f,"notes"),v(f,"findings"),v(f,"evidence"),v(f,"recommendations"),
                            v(f,"outcome"),v(f,"skills"),null,null,"yes".equals(v(f,"portfolio")),"","",null);
                    feedback = new GrcProjectService(s.manager(), true).updateProject(
                            n(f,"project"),v(f,"name"),v(f,"description"),v(f,"category"),v(f,"status"),work);
                    page="projects";
                }
                case "assignment" -> {
                    feedback = new GrcProjectService(s.manager(), true).saveAssignment(n(f,"project"),
                            v(f,"assignment"),List.of(v(f,"answer0"),v(f,"answer1"),v(f,"answer2")),
                            "yes".equals(v(f,"submit")));
                    page="projects";
                }
                case "task" -> {
                    feedback = new ProjectTaskService(s.manager(), true).createTask(n(f,"project"),v(f,"name"),v(f,"description"));
                    page="projects";
                }
                case "risk-owner" -> {
                    auth.requirePermission(Permission.APPROVE_RISK_DECISION);
                    feedback = new SecuredGrcActions(s.manager()).changeRiskOwner(n(f,"risk"), n(f,"owner"));
                    page = "risks";
                }
                case "risk-status" -> {
                    auth.requirePermission(Permission.APPROVE_RISK_DECISION);
                    feedback = new SecuredGrcActions(s.manager()).changeRiskStatus(n(f,"risk"),v(f,"status"));
                    page="risks";
                }
                default -> { respond(e,404,"text/plain","Not found"); return; }
            }
        } catch (SQLException ex) {
            feedback="BankGuard could not save the record.";
            page="overview";
        } catch (NumberFormatException ex) {
            feedback="Enter a valid whole number for each ID and rating.";
            page=action.startsWith("risk") ? "risks" : "overview";
        }
        // Feedback is encoded into a simple status flag, never an untrusted URL.
        String outcome = feedback.toLowerCase().contains("success") || feedback.toLowerCase().contains("recorded") || feedback.toLowerCase().contains("registered") || feedback.toLowerCase().contains("completed") || feedback.toLowerCase().contains("updated") || feedback.toLowerCase().contains("closed") ? "ok" : "notice";
        String shortMessage = feedback.length() > 240 ? feedback.substring(0,240) : feedback;
        String query = java.net.URLEncoder.encode(shortMessage, StandardCharsets.UTF_8);
        String anchor = page.equals("projects") && v(f,"project").matches("[0-9]+")
                ? "#project-" + v(f,"project") : "";
        redirect(e,"/workspace/"+page+"?result="+outcome+"&message="+query+anchor);
    }

    private void workspace(HttpExchange e, BrowserSession s, String page) throws IOException {
        SessionManager.Identity identity = s.manager().currentIdentity();
        if (identity == null) { redirect(e,"/login"); return; }
        AuthorizationService auth = new AuthorizationService(s.manager());
        if (!canOpen(page, auth)) {
            respond(e, 403, "text/plain; charset=UTF-8", "Access denied");
            return;
        }
        StringBuilder contents = new StringBuilder();
        if (page.equals("projects") || page.equals("portfolio")) {
            try {
                contents.append(PersonalWorkspacePage.render(s.manager(), s.csrf(), page.equals("portfolio"),
                        parseForm(e.getRequestURI().getRawQuery() == null ? "" : e.getRequestURI().getRawQuery()).get("assignment")));
            } catch (SQLException ex) {
                respond(e, 500, "text/plain", "Workspace temporarily unavailable");
                return;
            }
        } else {
            try (Connection db = DatabaseManager.connect()) {
                if (page.equals("overview")) {
                    contents.append(PersonalWorkspacePage.overview(s.manager(), identity.username()));
                } else if (page.equals("learning")) {
                    contents.append(LearningDashboardPage.render(new StructuredWorkspace(s.manager())));
                } else {
                    contents.append(content(db,page,auth,s.csrf()));
                }
            } catch (SQLException ex) {
                contents.append("<section class='surface access-note'><h2>Workspace temporarily unavailable</h2><p>Please verify that your local SQLite database is initialised.</p></section>");
            }
        }
        String query = e.getRequestURI().getRawQuery();
        if (query != null && query.length() < 1024) {
            Map<String,String> params = parseForm(query);
            String message=params.get("message");
            if (message != null && message.length() <= 240)
                contents.insert(0,"<div class='notice " + ("ok".equals(params.get("result")) ? "notice-ok" : "") + "' role='status'>"+esc(message)+"</div>");
        }
        html(e,200,shell(page,contents.toString(),identity.username(),s.csrf(),auth));
    }

    private static boolean canOpen(String page, AuthorizationService auth) {
        return switch (page) {
            case "overview", "projects", "portfolio", "learning" -> true;
            case "cro" -> auth.hasPermission(Permission.APPROVE_RISK_DECISION);
            case "people" -> auth.hasPermission(Permission.MANAGE_ACCOUNTS);
            case "audit" -> auth.hasPermission(Permission.MANAGE_ACCOUNTS)
                    || auth.hasPermission(Permission.VIEW_GRC_AUDIT);
            default -> auth.hasPermission(Permission.VIEW_GRC_RECORDS);
        };
    }

    private static String content(Connection db, String page, AuthorizationService auth, String csrf) throws SQLException {
        StringBuilder b=new StringBuilder();
        String head = switch(page) {
            case "cro" -> "CRO dashboard"; case "risks" -> "Risk register"; case "controls" -> "Control library";
            case "assessments" -> "Control assessments"; case "evidence" -> "Evidence register";
            case "findings" -> "Findings"; case "remediation" -> "Remediation";
            case "reviews" -> "Independent reviews"; case "projects" -> "GRC projects";
            case "audit" -> "Audit history"; default -> "People & access";
        };
        String sub = switch(page) {
            case "cro" -> "Management oversight, critical findings and outstanding corrective action.";
            case "risks" -> "Record, assess and monitor risks across the bank.";
            case "controls" -> "Protective measures, ownership and control objectives.";
            case "assessments" -> "Evidence-based testing of control effectiveness.";
            case "evidence" -> "Traceable references supporting your assessments.";
            case "findings" -> "Document weaknesses and monitor their closure.";
            case "remediation" -> "Corrective actions, deadlines and accountability.";
            case "reviews" -> "Independent decisions and segregation of duties.";
            case "audit" -> "A record of accountability and significant changes.";
            default -> "BankGuard employees and access responsibilities.";
        };
        b.append("<div class='page-intro'><div><div class='eyebrow'>GOVERNANCE WORKSPACE <span class='eyebrow-rule'></span> ").append(esc(head.toUpperCase())).append("</div><h1>").append(esc(head)).append("</h1><p class='lede'>").append(esc(sub)).append("</p></div>");
        String form = form(page,auth,csrf);
        if (form != null) b.append("<button type='button' class='primary' data-open='create-modal'><span>＋</span> ").append(page.equals("people") ? "Add employee" : page.equals("projects") ? "New project" : page.equals("reviews") ? "New review" : page.equals("remediation") ? "New action" : "New record").append("</button>");
        String other = extraForm(page,auth,csrf);
        if (other != null) b.append("<button type='button' class='secondary extra-trigger' data-open='secondary-modal'>"+switch(page){case "risks" -> "Change status";case "findings" -> "Close finding";case "remediation" -> "Complete action";case "reviews" -> "Verify remediation";default -> "Create task";}+"</button>");
        b.append("</div>");
        if (page.equals("cro")) {
            var snapshot = new ManagementDashboardService().generateDashboard();
            var report = snapshot.summary();
            b.append("<p>Reporting date ").append(snapshot.asOfDate()).append("</p><div class='stat-grid'>")
                    .append(stat("Total IT risks", report.totalRisks(), "Current risk register", "risks"))
                    .append(stat("High-priority findings", report.highRiskFindings(), "High and Critical, unresolved", "findings"))
                    .append(stat("Overdue remediation", report.overdueActions(), "Actions past deadline", "remediation"))
                    .append(stat("Awaiting verification", report.awaitingVerification(), "Review required", "reviews"))
                    .append(stat("Completed actions", report.completedActions(), "Recorded corrective work", "remediation"))
                    .append("</div><section class='surface project-panel'><h2>Risk score distribution</h2>");
            int low = number(db, "SELECT COUNT(*) FROM risks WHERE risk_score BETWEEN 1 AND 5");
            int moderate = number(db, "SELECT COUNT(*) FROM risks WHERE risk_score BETWEEN 6 AND 14");
            int high = number(db, "SELECT COUNT(*) FROM risks WHERE risk_score BETWEEN 15 AND 25");
            int max = Math.max(1, Math.max(low, Math.max(moderate, high)));
            b.append(bar("Low (1–5)", low, max)).append(bar("Moderate (6–14)", moderate, max))
                    .append(bar("High (15–25)", high, max)).append("</section>");
            b.append("<section class='surface project-panel'><h2>Escalated findings</h2>");
            if (snapshot.highPriorityFindings().isEmpty()) b.append("<p>No high-priority findings.</p>");
            else {
                b.append("<ul>");
                for (var finding : snapshot.highPriorityFindings()) {
                    b.append("<li>#").append(finding.findingId()).append(" · ").append(esc(finding.findingTitle()))
                            .append(" · ").append(esc(finding.severity())).append(" · ")
                            .append(esc(finding.ownerName())).append(" · ").append(esc(finding.dueDate())).append("</li>");
                }
                b.append("</ul>");
            }
            b.append("</section><section class='surface project-panel'><h2>Overdue corrective work</h2>");
            if (snapshot.overdueActions().isEmpty()) b.append("<p>No overdue actions.</p>");
            else {
                b.append("<ul>");
                for (var action : snapshot.overdueActions()) {
                    b.append("<li>#").append(action.actionId()).append(" · ").append(esc(action.description()))
                            .append(" · ").append(esc(action.assignedEmployee())).append(" · ")
                            .append(esc(action.dueDate())).append("</li>");
                }
                b.append("</ul>");
            }
            b.append("</section>");
            b.append(table(db,"Risk ownership", "SELECT risk_id AS ID, title AS Risk, name AS Owner, risk_score AS Score, status AS Status FROM risks LEFT JOIN users ON owner_id=user_id ORDER BY risk_score DESC", "risks"));
            b.append(table(db,"Monthly governance activity",
                    "SELECT substr(changed_at,1,7) AS Month, COUNT(*) AS Decisions FROM audit_logs GROUP BY Month ORDER BY Month DESC LIMIT 12", "cro"));
            b.append(table(db,"Governance decisions", "SELECT risk_id AS Risk, action AS Action, new_value AS Decision, changed_at AS Date FROM audit_logs ORDER BY audit_id DESC LIMIT 100", "cro"));
        } else {
            String sql = switch(page) {
                case "risks" -> "SELECT risk_id AS ID, title AS Risk, description AS Description, likelihood AS Likelihood, impact AS Impact, risk_score AS Score, status AS Status, owner_id AS Owner FROM risks ORDER BY risk_id DESC LIMIT 150";
                case "controls" -> "SELECT control_id AS ID, control_name AS Control, control_objective AS Objective, control_type AS Type, risk_id AS Risk, status AS Status, owner_id AS Owner FROM grc_controls ORDER BY control_id DESC LIMIT 150";
                case "assessments" -> "SELECT test_id AS ID, control_id AS Control, assessment_period AS Period, test_procedure AS Procedure, conclusion AS Conclusion, tested_by AS Tester, tested_at AS Date FROM grc_control_tests ORDER BY test_id DESC LIMIT 150";
                case "evidence" -> "SELECT evidence_id AS ID, evidence_name AS Evidence, test_id AS Assessment, evidence_source AS Source, evidence_reference AS Reference, recorded_at AS Date FROM grc_evidence ORDER BY evidence_id DESC LIMIT 150";
                case "findings" -> "SELECT finding_id AS ID, finding_title AS Finding, severity AS Severity, status AS Status, due_date AS Due, owner_id AS Owner, test_id AS Assessment FROM grc_findings ORDER BY finding_id DESC LIMIT 150";
                case "remediation" -> "SELECT action_id AS ID, action_description AS Action, finding_id AS Finding, status AS Status, due_date AS Due, assigned_to AS Assigned, completion_evidence AS Evidence FROM grc_remediation_actions ORDER BY action_id DESC LIMIT 150";
                case "reviews" -> "SELECT review_id AS ID, test_id AS Assessment, decision AS Decision, reviewer_id AS Reviewer, review_notes AS Notes, reviewed_at AS Date FROM grc_assessment_reviews ORDER BY review_id DESC LIMIT 150";
                case "audit" -> "SELECT audit_id AS ID, risk_id AS Risk, action AS Action, old_value AS Previous, new_value AS Updated, changed_by AS Employee, changed_at AS Date FROM audit_logs ORDER BY audit_id DESC LIMIT 150";
                default -> "SELECT u.user_id AS Employee, u.name AS Name, a.account_id AS Account, a.username AS Login, COALESCE(a.account_status,'Not configured') AS Status, (SELECT group_concat(r.role_name, ', ') FROM auth_account_roles ar JOIN auth_roles r USING(role_id) WHERE ar.account_id=a.account_id) AS Roles FROM users u LEFT JOIN auth_accounts a ON a.employee_id=u.user_id ORDER BY u.user_id LIMIT 150";
            };
            if (!page.equals("audit") || auth.hasPermission(Permission.VIEW_GRC_AUDIT)) {
                b.append(table(db,head,sql,page));
            }
            if (page.equals("risks") && auth.hasPermission(Permission.APPROVE_RISK_DECISION)) {
                b.append("<section class='surface project-panel'>")
                        .append(adminForm("risk-owner", "Reassign risk owner",
                                input("risk", "Risk ID", "number") + input("owner", "New employee ID", "number"), csrf))
                        .append("</section>");
            }
            if (page.equals("findings")) {
                b.append(table(db, "Closure history", "SELECT finding_id AS Finding, verification_id AS Verification, closed_by AS Officer, closure_notes AS Reason, closed_at AS Date FROM grc_finding_closures ORDER BY closure_id DESC LIMIT 150", "findings"));
            }
            if (page.equals("reviews")) {
                b.append("<div class='secondary-grid'>").append(table(db,"Remediation verification","SELECT verification_id AS ID, finding_id AS Finding, decision AS Decision, reviewer_id AS Reviewer, verification_notes AS Notes, verified_at AS Date FROM grc_remediation_verifications ORDER BY verification_id DESC LIMIT 75","reviews"))
                .append("</div>");
            }
            if (page.equals("people")) {
                String account = input("account", "Account ID", "number");
                String roles = choice("role", "Role", "RISK_ANALYST", "IT_OPERATIONS_MANAGER",
                        "INDEPENDENT_REVIEWER", "INTERNAL_AUDITOR", "CRO", "ADMIN");
                b.append("<section class='surface project-panel'><h2>Manage accounts</h2>")
                        .append(adminForm("assign-role", "Assign role", account + roles, csrf))
                        .append(adminForm("unlock-account", "Unlock account", account, csrf))
                        .append(adminForm("disable-account", "Disable account", account, csrf))
                        .append(adminForm("reset-password", "Reset password",
                                account + input("password", "New password", "password"), csrf))
                        .append("</section>");
            }
            if (page.equals("audit")) {
                b.append("<div class='secondary-grid'>").append(table(db,"Security events","SELECT audit_id AS ID, event_type AS Event, actor_account_id AS Actor, target_account_id AS Target, event_details AS Details, created_at AS Date FROM security_audit_logs ORDER BY audit_id DESC LIMIT 75","audit"))
                .append("</div>");
            }
        }
        if (form != null) b.append("<div class='modal-backdrop' id='create-modal' aria-hidden='true'><div class='modal' role='dialog' aria-modal='true' aria-labelledby='modal-title'><div class='modal-header'><div><div class='eyebrow'>NEW WORK ITEM</div><h2 id='modal-title'>").append(esc(head)).append("</h2></div><button class='icon-button' data-close aria-label='Close dialog'>✕</button></div>").append(form).append("</div></div>");
        if (other != null) b.append("<div class='modal-backdrop' id='secondary-modal' aria-hidden='true'><div class='modal' role='dialog' aria-modal='true' aria-labelledby='secondary-title'><div class='modal-header'><div><div class='eyebrow'>GOVERNED ACTION</div><h2 id='secondary-title'>Record decision</h2></div><button class='icon-button' data-close aria-label='Close dialog'>✕</button></div>").append(other).append("</div></div>");
        return b.toString();
    }

    private static String adminForm(String action, String label, String fields, String csrf) {
        return "<details><summary>" + label + "</summary><form class='work-form' method='post' action='/actions/"
                + action + "'><input type='hidden' name='csrf' value='" + esc(csrf) + "'>" + fields
                + "<button class='primary' type='submit'>" + label + "</button></form></details>";
    }

    private static String form(String page, AuthorizationService a, String csrf) {
        String name = "", fields = "";
        switch(page) {
            case "risks" -> { if(!a.hasPermission(Permission.REGISTER_RISK)) return null; name="risk";
                fields=input("title","Risk title","text")+area("description","Risk description")+input("likelihood","Likelihood (1–5)","number")+input("impact","Impact (1–5)","number")+input("owner","Owner employee ID","number"); }
            case "controls" -> { if(!a.hasPermission(Permission.RECORD_ASSESSMENT)) return null; name="control";
                fields=input("risk","Linked risk ID","number")+input("name","Control name","text")+area("objective","Control objective")+choice("type","Control type","Preventive","Detective","Corrective")+input("owner","Owner employee ID","number")+input("frequency","Frequency","text"); }
            case "assessments" -> { if(!a.hasPermission(Permission.RECORD_ASSESSMENT)) return null; name="assessment";
                fields=input("control","Control ID","number")+input("period","Assessment period","text")+area("procedure","Test procedure")+area("results","Test results")+choice("conclusion","Conclusion","Effective","Ineffective","Inconclusive","Not Tested"); }
            case "evidence" -> { if(!a.hasPermission(Permission.REGISTER_EVIDENCE)) return null; name="evidence";
                fields=input("test","Assessment ID","number")+input("name","Evidence name","text")+input("source","Source","text")+area("description","What does the evidence show?")+input("reference","Evidence reference","text"); }
            case "findings" -> { if(a.hasPermission(Permission.RECORD_ASSESSMENT)) {name="finding";fields=input("test","Assessment ID","number")+input("title","Finding title","text")+area("description","Finding description")+choice("severity","Severity","Low","Medium","High","Critical")+input("owner","Owner employee ID","number")+input("due","Due date","date");}
                else if(a.hasPermission(Permission.CLOSE_FINDING)) {name="close";fields=input("finding","Finding ID","number")+area("notes","Closure decision notes");} else return null; }
            case "remediation" -> { if(!a.hasPermission(Permission.MANAGE_REMEDIATION)) return null; name="remediation";
                fields=input("finding","Finding ID","number")+area("description","Corrective action")+input("assignee","Assigned employee ID","number")+input("due","Due date","date"); }
            case "reviews" -> { if(a.hasPermission(Permission.REVIEW_ASSESSMENT)){name="review";fields=input("test","Assessment ID","number")+choice("decision","Decision","Approved","Rejected")+area("evidence","Evidence assessment")+area("notes","Review notes");}
                else if(a.hasPermission(Permission.VERIFY_REMEDIATION)){name="verify";fields=input("finding","Finding ID","number")+choice("decision","Decision","Verified","Rejected")+area("evidence","Evidence assessment")+area("notes","Verification notes");} else return null; }
            case "people" -> { if(!a.hasPermission(Permission.MANAGE_ACCOUNTS)) return null; name="employee";
                fields=input("name","Employee full name","text")+input("username","Username","text")+"<label class='field'><span>Temporary password (12+ characters)</span><input type='password' autocomplete='new-password' name='password' minlength='12' maxlength='1024' required></label>"+choice("role","Employee role","RISK_ANALYST","IT_OPERATIONS_MANAGER","INDEPENDENT_REVIEWER","INTERNAL_AUDITOR","CRO","ADMIN"); }
            default -> { return null; }
        }
        return "<form class='work-form' method='post' action='/actions/"+name+"'><input type='hidden' name='csrf' value='"+esc(csrf)+"'><div class='form-fields'>"+fields+"</div><div class='form-actions'><button class='secondary' type='button' data-close>Cancel</button><button class='primary' type='submit'>Save to BankGuard</button></div></form>";
    }
    private static String extraForm(String page, AuthorizationService a, String csrf) {
        String type,fields;
        switch(page) {
            case "risks" -> { if(!a.hasPermission(Permission.APPROVE_RISK_DECISION)) return null;type="risk-status";fields=input("risk","Risk ID","number")+choice("status","New status","Open","In Progress","Mitigated","Closed");}
            case "findings" -> { if(!a.hasPermission(Permission.CLOSE_FINDING)) return null;type="close";fields=input("finding","Finding ID","number")+area("notes","Closure justification");}
            case "remediation" -> { if(!a.hasPermission(Permission.MANAGE_REMEDIATION)) return null;type="complete";fields=input("action","Action ID","number")+input("reference","Completion evidence reference","text");}
            case "reviews" -> { if(!a.hasPermission(Permission.VERIFY_REMEDIATION)) return null;type="verify";fields=input("finding","Finding ID","number")+choice("decision","Verification decision","Verified","Rejected")+area("evidence","Evidence assessment")+area("notes","Verification notes");}
            default -> {return null;}
        }
        return "<form class='work-form' method='post' action='/actions/"+type+"'><input type='hidden' name='csrf' value='"+esc(csrf)+"'><div class='form-fields'>"+fields+"</div><div class='form-actions'><button class='secondary' type='button' data-close>Cancel</button><button class='primary' type='submit'>Confirm action</button></div></form>";
    }
    static String input(String id,String label,String type){return "<label class='field'><span>"+esc(label)+"</span><input name='"+id+"' type='"+type+"' maxlength='"+(type.equals("password")?1024:500)+"' "+(type.equals("number")?"min='1' step='1' ":"")+"required></label>";}
    static String area(String id,String label){return "<label class='field span-full'><span>"+esc(label)+"</span><textarea name='"+id+"' rows='3' maxlength='2500' required></textarea></label>";}
    static String choice(String id,String label,String... options){StringBuilder b=new StringBuilder("<label class='field'><span>"+esc(label)+"</span><select name='"+id+"'>");for(String o:options)b.append("<option value='").append(esc(o)).append("'>").append(esc(o)).append("</option>");return b.append("</select></label>").toString();}

    private static String table(Connection db,String title,String sql,String page) throws SQLException {
        StringBuilder b=new StringBuilder("<section class='surface data-surface'><div class='section-heading table-heading'><div><h2>").append(esc(title)).append("</h2><p>Records stored in your local BankGuard database</p></div><div class='table-tools'><span class='live-dot'></span><span>LIVE RECORDS</span><input type='search' class='table-search' placeholder='Search records…' aria-label='Search ").append(esc(title)).append("'></div></div><div class='table-scroll'><table><thead><tr>");
        try (PreparedStatement ps=db.prepareStatement(sql);ResultSet rs=ps.executeQuery()) {
            ResultSetMetaData md=rs.getMetaData();int cols=md.getColumnCount();
            for(int i=1;i<=cols;i++)b.append("<th>").append(esc(md.getColumnLabel(i))).append("</th>");
            b.append("</tr></thead><tbody>");int count=0;
            while(rs.next()) {
                count++;
                if (md.getColumnLabel(1).equalsIgnoreCase("ID") && rs.getString(1).matches("[0-9]+")) {
                    b.append("<tr id='record-").append(rs.getString(1)).append("'>");
                } else {
                    b.append("<tr>");
                }
                for(int i=1;i<=cols;i++){
                String label=md.getColumnLabel(i), value=rs.getString(i);
                b.append("<td>");
                if (value == null) b.append("<span class='subtle'>—</span>");
                else if (label.equalsIgnoreCase("status")||label.equalsIgnoreCase("severity")||label.equalsIgnoreCase("conclusion")||label.equalsIgnoreCase("decision")) b.append("<span class='status ").append(statusClass(value)).append("'><span class='status-dot'></span>").append(esc(value)).append("</span>");
                else if(label.equalsIgnoreCase("score")) b.append("<strong class='score ").append(numberClass(value)).append("'>").append(esc(value)).append("</strong>");
                else if (value.matches("[0-9]+") && referencePage(label) != null) {
                    b.append("<a href='/workspace/").append(referencePage(label)).append("#record-")
                            .append(value).append("'>").append(value).append("</a>");
                } else b.append(esc(value));
                b.append("</td>");
            }b.append("</tr>");}
            if(count==0)b.append("<tr class='empty-row'><td colspan='").append(cols).append("'><div class='empty-state'><span>◎</span><h3>No records yet</h3><p>Records will appear here when they are added to BankGuard.</p></div></td></tr>");
        }
        return b.append("</tbody></table></div><div class='table-footer'><span>Showing up to 150 records</span><span>Local database · SQLite</span></div></section>").toString();
    }
    private static String referencePage(String label) {
        return switch (label) {
            case "Risk" -> "risks";
            case "Control" -> "controls";
            case "Assessment" -> "assessments";
            case "Finding" -> "findings";
            default -> null;
        };
    }

    private static String numberClass(String s){try{return Integer.parseInt(s)>=15?"score-high":"score-normal";}catch(Exception ex){return "score-normal";}}
    private static String statusClass(String s){String v=s.toLowerCase();return v.contains("critical")||v.contains("high")||v.contains("reject")||v.contains("ineffective")?"status-red":v.contains("progress")||v.contains("review")||v.contains("medium")||v.contains("open")||v.contains("inconclusive")?"status-amber":"status-green";}
    private static String stat(String title,int n,String note,String page){return "<a class='stat-card' href='/workspace/"+page+"'><div class='stat-top'><span>"+esc(title)+"</span><span class='stat-arrow'>↗</span></div><div class='stat-value' data-count='"+n+"'>"+n+"</div><div class='stat-caption'>"+esc(note)+"</div></a>";}
    private static String bar(String label, int value, int max) {
        return "<label class='bar-row'>" + esc(label) + " · " + value
                + "<meter min='0' max='" + max + "' value='" + value + "'></meter></label>";
    }
    private static int number(Connection c,String sql)throws SQLException{try(PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){return r.next()?r.getInt(1):0;}}
    private static String shell(String page,String body,String username,String csrf,AuthorizationService auth){
        StringBuilder b=new StringBuilder(docHead("BankGuard · "+page));
        b.append("<div class='app-shell'><div class='mobile-shade' data-close-sidebar></div><aside class='sidebar' id='sidebar'><a class='side-brand' href='/workspace/overview'><img src='/assets/shield.png' alt='BankGuard shield logo'><span><strong>BankGuard</strong><small>GOVERNANCE PLATFORM</small></span></a><div class='side-rule'></div>");
        b.append("<nav aria-label='Primary navigation'><div class='nav-section'>WORKSPACE</div>");
        String[] icons={"▦","◈","◇","▤","▥","▣","▧","↗","◉","▦","≡","♙","▤","◇"};
        String[] labels={"Overview","CRO dashboard","Risk register","Controls","Assessments","Evidence","Findings","Remediation","Reviews","Projects","Audit trail","People & access","Portfolio","Learning"};
        for(int i=0;i<PAGES.length;i++){
            if (!canOpen(PAGES[i],auth)) continue;
            b.append("<a href='/workspace/").append(PAGES[i]).append("' class='nav-link ").append(page.equals(PAGES[i])?"current":"").append("' ").append(page.equals(PAGES[i])?"aria-current='page'":"").append("><span class='nav-icon' aria-hidden='true'>").append(icons[i]).append("</span>").append(labels[i]).append("</a>");
        }
        if (auth.hasPermission(Permission.APPROVE_RISK_DECISION)) {
            b.append("<a class='nav-link' href='/project-risk-acceptance'>Assigned risk decisions</a>");
        }
        if (auth.hasPermission(Permission.MANAGE_REMEDIATION)) {
            b.append("<a class='nav-link' href='/project-actions'>Assigned remediation</a>");
        }
        if (auth.hasPermission(Permission.VERIFY_REMEDIATION)) {
            b.append("<a class='nav-link' href='/project-review'>Assigned project reviews</a>");
        }
        b.append("</nav><div class='sidebar-bottom'><div class='local-indicator'><span></span>LOCAL WORKSPACE</div><span>BankGuard · Offline-first</span></div></aside><div class='main-region'><header class='topbar'><div class='top-left'><button class='menu-toggle icon-button' data-sidebar aria-controls='sidebar' aria-expanded='false' aria-label='Open navigation'>☰</button><div class='breadcrumbs'>WORKSPACE <span>/</span> ").append(esc(page.toUpperCase())).append("</div></div><div class='top-right'><span class='environment-chip'><span></span> LOCAL ENVIRONMENT</span><div class='account'><span class='avatar'>").append(esc(username.substring(0,1).toUpperCase())).append("</span><span class='account-name'>").append(esc(username)).append("</span></div><form method='post' action='/logout' class='logout-form'><input type='hidden' name='csrf' value='").append(esc(csrf)).append("'><button class='signout' type='submit'>Sign out</button></form></div></header><main class='main-content'>").append(body).append("<footer class='footer'><span>© BankGuard · Risk. Control. Accountability.</span><span>LOCAL SYSTEM · JAVA / SQLITE</span></footer></main></div></div><script src='/assets/app.js' defer></script></body></html>");
        return b.toString();
    }
    private void setup(HttpExchange e) throws IOException {
        // The setup form is never accepted from an external website.
        if (!sameOrigin(e)) {html(e,403,setupPage("Invalid origin."));return;}
        Map<String,String> form=readForm(e);
        if (!setupCsrf.equals(form.get("csrf"))) {html(e,403,setupPage("Invalid setup request. Reload this page."));return;}
        char[] password=form.getOrDefault("password","").toCharArray();
        char[] confirmation=form.getOrDefault("confirm","").toCharArray();
        try {
            if(!Arrays.equals(password,confirmation)) throw new IllegalArgumentException("Passwords do not match.");
            WebAccountProvisioning.firstAdministrator(v(form,"name"),v(form,"username"),password);
            redirect(e,"/login");
        } catch(IllegalArgumentException | IllegalStateException | SQLException ex) {
            html(e,400,setupPage(ex instanceof IllegalArgumentException ? ex.getMessage() : "Setup could not be completed. Please check the account details."));
        } finally {Arrays.fill(password,'\0');Arrays.fill(confirmation,'\0');}
    }
    private String setupPage(String error) {
        return docHead("Create your account · BankGuard")+"<div class='login-shell'><section class='login-hero'><div class='login-brand'><img src='/assets/shield.png' alt='BankGuard'><span>BANKGUARD<br><small>GOVERNANCE PLATFORM</small></span></div><div class='login-statement'><div class='eyebrow'>LOCAL SETUP · FIRST USE</div><h1>Make it<br><em>yours.</em></h1><p>Create the first BankGuard account in your browser. No terminal passwords required.</p></div></section><section class='login-panel'><div class='login-form-wrap'><div class='login-overline'>ONE-TIME SETUP</div><h2>Create your account.</h2><p class='login-help'>This account can manage employees and start a personal workspace. Setup closes once the administrator is created.</p>"+(error==null?"":"<div class='login-error' role='alert'>"+esc(error)+"</div>")+"<form method='post' action='/setup'><input type='hidden' name='csrf' value='"+esc(setupCsrf)+"'><label class='login-field'>Full name<input name='name' maxlength='100' autocomplete='name' required autofocus></label><label class='login-field'>Username<input name='username' minlength='3' maxlength='50' autocomplete='username' required></label><label class='login-field'>Password<input type='password' name='password' minlength='12' maxlength='1024' autocomplete='new-password' required></label><label class='login-field'>Confirm password<input type='password' name='confirm' minlength='12' maxlength='1024' autocomplete='new-password' required></label><button type='submit' class='login-submit'>Create BankGuard account →</button></form><div class='login-bottom-note'>Runs only on this computer · Your password is hashed before storage</div></div></section></div><script src='/assets/app.js' defer></script></body></html>";
    }
    private static String showcase() {
        return docHead("About BankGuard") + """
                <main class='showcase'>
                  <img src='/assets/brand.jpg' alt='BankGuard'>
                  <h1>BankGuard</h1>
                  <p class='lede'>Practise governance, risk management, compliance and business analysis at Ubuntu Digital Bank, a fictional South African bank.</p>
                  <section class='surface project-panel'>
                    <h2>Governance workflow</h2>
                    <p>Identify a risk, document its controls, test those controls, record evidence and findings, then track remediation through independent verification and closure.</p>
                    <h2>Business analysis case study</h2>
                    <p>Analyse fragmented remediation tracking, define stakeholder needs and translate sign-off rules into testable requirements.</p>
                    <h2>Local architecture</h2>
                    <p>The browser connects to a Java 17 service on this computer. SQLite stores records locally. Learning feedback uses offline rules and the case studies use simulated evidence.</p>
                    <a class='primary' href='/'>Open local workspace</a>
                  </section>
                </main></body></html>
                """;

    }
    private String loginPage(boolean invalid){return docHead("Sign in · BankGuard")+"<div class='login-shell'><section class='login-hero'><div class='login-brand'><img src='/assets/shield.png' alt='BankGuard shield logo'><span>BANKGUARD<br><small>GOVERNANCE PLATFORM</small></span></div><div class='login-statement'><div class='eyebrow'>RISK · CONTROL · ACCOUNTABILITY</div><h1>Clarity in every<br><em>decision.</em></h1><p>An integrated workspace for banking governance, technology risk and compliance.</p><div class='hero-rule'></div><span>BUILT FOR ASSURANCE.</span></div><div class='login-hero-foot'>SECURE LOCAL ENVIRONMENT <span>01 / 01</span></div></section><section class='login-panel'><div class='login-form-wrap'><div class='login-overline'>BANKGUARD WORKSPACE</div><h2>Welcome back.</h2><p class='login-help'>Sign in with your BankGuard employee credentials.</p>"+(invalid?"<div class='login-error' role='alert'>Sign-in failed. Check your credentials or account status.</div>":"")+"<form action='/login' method='post'><input type='hidden' name='csrf' value='"+esc(setupCsrf)+"'><label class='login-field'>Username<input type='text' name='username' maxlength='100' autocomplete='username' placeholder='Your username' required autofocus></label><label class='login-field'>Password<input type='password' name='password' autocomplete='current-password' placeholder='Enter your password' required></label><button class='login-submit' type='submit'>Sign in to workspace <span>→</span></button></form><div class='login-bottom-note'><span class='note-indicator'></span> Protected access · Activity is governed by your assigned role</div></div><div class='login-side-footer'>BankGuard <span>Local-only web application</span></div></section></div><script src='/assets/app.js' defer></script></body></html>";}
    private static String docHead(String title){return "<!doctype html><html lang='en'><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width,initial-scale=1'><meta name='theme-color' content='#1f3b56'><title>"+esc(title)+"</title><link rel='stylesheet' href='/assets/app.css'></head><body>";}
    private BrowserSession session(HttpExchange e){String t=cookie(e);if(t==null)return null;BrowserSession s=sessions.get(t);if(s!=null&&!s.manager().isAuthenticated()){sessions.remove(t);return null;}return s;}
    private static String cookie(HttpExchange e){String raw=e.getRequestHeaders().getFirst("Cookie");if(raw==null)return null;for(String c:raw.split(";")){String v=c.trim();if(v.startsWith(COOKIE+"="))return v.substring(COOKIE.length()+1);}return null;}
    private static boolean sameOrigin(HttpExchange e){String origin=e.getRequestHeaders().getFirst("Origin");return origin==null||origin.equals("http://" + e.getLocalAddress().getHostString() + ":" + e.getLocalAddress().getPort());}
    private static Map<String,String> readForm(HttpExchange e)throws IOException{String type=e.getRequestHeaders().getFirst("Content-Type");if(type==null||!type.startsWith("application/x-www-form-urlencoded"))throw new IllegalArgumentException("Unsupported form content type");byte[] bytes=e.getRequestBody().readNBytes(MAX_FORM_BYTES+1);if(bytes.length>MAX_FORM_BYTES)throw new IllegalArgumentException("Form too long");return parseForm(new String(bytes,StandardCharsets.UTF_8));}
    private static Map<String,String> parseForm(String raw){Map<String,String> data=new HashMap<>();for(String pair:raw.split("&")){String[] p=pair.split("=",2);if(p.length==2)data.put(URLDecoder.decode(p[0],StandardCharsets.UTF_8),URLDecoder.decode(p[1],StandardCharsets.UTF_8));}return data;}
    private static int n(Map<String,String> f,String k){return Integer.parseInt(f.getOrDefault(k,"").trim());}
    private static String v(Map<String,String> f,String k){return f.getOrDefault(k,"").trim();}
    private static String token(){byte[] x=new byte[32];RANDOM.nextBytes(x);String t=Base64.getUrlEncoder().withoutPadding().encodeToString(x);Arrays.fill(x,(byte)0);return t;}
    static String esc(String s){if(s==null)return "";return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    private static void asset(HttpExchange e,String path,String type)throws IOException{try(InputStream in=LocalWebServer.class.getClassLoader().getResourceAsStream(path)){if(in==null){respond(e,404,"text/plain","Not found");return;}byte[] data=in.readAllBytes();e.getResponseHeaders().set("Content-Type",type);e.getResponseHeaders().set("Cache-Control","private, max-age=3600");e.sendResponseHeaders(200,data.length);try(var out=e.getResponseBody()){out.write(data);}}}
    private static void html(HttpExchange e,int code,String body)throws IOException{respond(e,code,"text/html; charset=UTF-8",body);}
    private static void respond(HttpExchange e,int code,String type,String body)throws IOException{byte[] data=body.getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type",type);e.sendResponseHeaders(code,data.length);try(var out=e.getResponseBody()){out.write(data);}}
    private static void redirect(HttpExchange e,String target)throws IOException{e.getResponseHeaders().set("Location",target);e.sendResponseHeaders(303,-1);}
}
