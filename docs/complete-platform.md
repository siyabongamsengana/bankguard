# BankGuard complete-platform development

## Baseline and architecture

Development started from PR #3 at `ba08717` because `main` at `00228dc`
lacked the structured workspace. PR #3 remains a separate review. The
application continues to use Java 17, Maven, SQLite, plain browser assets
and the original navy-and-gold branding. The existing bank-wide GRC workflow,
console, authentication and earlier migrations remain in place.

The baseline had a single fixed PCI scenario and owner-only records without
a project-level verification route. The new scenario catalogue uses a stable
ID per definition. The review service owns delegation, immutable decisions
and closure validation. Existing project summaries reveal only their
previously defined public-to-members fields. Project review access uses a
separate, explicitly delegated package.

## Run on Windows

1. Download the source ZIP from the development branch. Extract it beside the
   existing folder and open the new folder containing `pom.xml` in VS Code.
2. In PowerShell, run `java -version` and `mvn -version`. Both should report
   Java 17. If Maven uses another JDK, set `JAVA_HOME` to your Java 17
   installation and reopen the terminal.
3. From the project root, run:

   ```powershell
   mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies "-DincludeScope=runtime"
   java -cp "target/classes;target/dependency/*" com.bankguard.web.WebApp
   ```

4. Open <http://127.0.0.1:8080>. On a new database, create the first
   administrator. Use **People & access** to create separate Analyst and
   Independent Reviewer accounts. When testing an upgrade, first stop
   BankGuard and back up the database. Set
   `"-Dbankguard.db.url=jdbc:sqlite:C:/path/to/copy.db"` before `-cp` to use a
   disposable copy. Launch requires no internet access after dependencies
   have been installed.

## Owner acceptance checklist

- Create a project, open **GRC workspace → Guided simulation**, and choose a
  scenario before the first submission. Read the fictional document and
  use the linked register to save the requested deliverable. Use its record
  ID when submitting reasoning. Start a separate project for a reattempt.
- For the PCI case, record segmentation scope and evidence, risk, and finding
  `UDB-PCI-001`. Link the risk and evidence. Add remediation, document the
  missed deadline and conditional extension, request missing evidence, and
  record an inconclusive follow-up. The case uses PCI DSS v4.0.1 as a learning
  reference, especially requirements 12.5.2 for scope confirmation and 11.4.5
  for segmentation testing where segmentation is used. See the [PCI Security
  Standards Council document library](https://www.pcisecuritystandards.org/document_library/).
- Once the fictional IT team completes corrective work, mark each linked action
  **Implemented** and link its **Collected** or **Reviewed** evidence. In
  **Independent reviews**, request review by the independent account.
- Sign in as that reviewer, open **Assigned project reviews**, inspect the
  submitted package, and record a reasoned decision. A reviewer cannot open
  the owner's project, register downloads or project PDF through this grant.
- Sign in as the owner, close the verified finding with a reason, and check the
  activity history. If work changes before closure, request fresh verification.
  A closed finding must be reopened through the review page before editing it.
- Download the branded project PDF and a register CSV. Mark the project
  **Completed** and select private portfolio inclusion. Sign out and back in
  to verify that the scenario, decisions and portfolio entry remain available.
- Try the owner's project URL and downloads with a different account. Verify
  access is denied. Keyboard navigation and reduced-motion behaviour can be
  checked without changing application data.

## Database and security

- `v019_project_reviews.sql` adds requests and append-only decisions. A
  request is pinned to the submitted revisions and stores only the finding,
  direct evidence and assessments, corrective actions and their evidence.
  The backend requires the Independent Reviewer role at decision time.
  Owners cannot review their own submission. Named assignees matching the
  reviewer's username or employee name are excluded. Owner closure requires
  every linked action to be implemented with collected evidence, and a
  matching verified decision.
- `v020_scenario_selection.sql` adds a selected scenario per project.
  Existing PCI responses continue to resolve to the same scenario and stage.
  Scenario selection locks after the first submission. Each of the five
  additional scenarios uses a versioned ID. Later content changes should
  use a new version whenever stage identity or requirements change.
- Revised remediation dates require a fresh justification. The old date
  stays in revision history. Register CSV streams owner-authorised rows
  and neutralises spreadsheet formulas in exported cells. The owner
  dashboard aggregates only their records, separately from bank-wide CRO
  reporting.
- Migrations are additive. For recovery, stop BankGuard and restore the
  backed-up database to a separate file, then use the previous build against
  that copy. Never make the only copy your migration test.

## Verification and readiness

- Java 17 and Maven ran all 134 Java and HTTP tests.
- Chromium ran the earlier acceptance suite and PCI through independent
  verification, gated closure, PDF, CSV, private portfolio and re-login.
  Separate service tests exercised all five other multi-stage scenarios and
  stale approval, wrong reviewer, unauthorised project access and formula
  escaping.
- The 900-record service fixture created 100 risks, 200 controls, 300 evidence
  records, 100 findings and 200 remediation drafts with substantial narratives,
  history and links. It checked totals, late-page retrieval and relationships.
  The final local run took 2.57 seconds for the fixture and its checks.
  This measures service and database work on the testing host.
- A copied v1.8 database passed two upgrades. Its earlier scope, response and
  feedback survived, integrity and foreign-key checks passed, and the original
  checksum stayed unchanged.

**Review milestone.** The five additional scenarios are short and have service
coverage. The PCI scenario has browser coverage. The rubric validates linked
stage deliverables and provides transparent topic guidance without assigning
an unsupported judgement score. Separate account IDs are enforced, but
remediation assignee names remain free text. Evidence remains metadata-only.
Project-level risk-acceptance authority, record archival, formal approval
conditions, report snapshots, in-project reattempt history, deeper CRO
analytics, and Firefox, WebKit and assistive-technology testing remain open.
