# BankGuard completion-branch validation

This build adds durable evidence, report versions, project lifecycle controls,
account-linked remediation and CRO acceptance on top of the existing Java 17,
Maven and SQLite application. The original branding and bank-wide GRC
workflows remain. It is available for owner acceptance testing.

## Windows installation and recovery

1. Download and extract the source ZIP beside the existing app folder. In
   VS Code, open the folder that contains `pom.xml`.
2. Install Java 17 and Apache Maven. In PowerShell, verify `java -version`
   and `mvn -version`. If Maven reports a different Java version, correct
   `JAVA_HOME` and reopen the terminal.
3. Run from the project root:

   ```powershell
   mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies "-DincludeScope=runtime"
   java -cp "target/classes;target/dependency/*" com.bankguard.web.WebApp
   ```

4. Open <http://127.0.0.1:8080>. Create the first administrator on a new
   database. In **People & access**, provision separate Analyst, IT Operations
   Manager, Independent Reviewer and CRO accounts. Use your own test
   credentials. Fictional data is built into all six simulation categories.
5. Stop BankGuard before copying an existing database. Keep the original
   backup untouched. To test the upgrade on a copy, pass
   `"-Dbankguard.db.url=jdbc:sqlite:C:/path/to/copy.db"` before `-cp`. If
   recovery is needed, stop the new build and run the previous build against a
   fresh copy of that backup. Attachments and report snapshots are stored in
   SQLite and are included with the database backup.

A failed build may need Maven dependency downloads on first use. Once the
dependencies are present, normal use is offline. If port 8080 is occupied,
stop the other process before launching the web app.

## User workflow and acceptance checklist

| Start in | Perform and verify |
| --- | --- |
| **Learning** | Open a project or create one. Choose a scenario before submitting the first stage. In the guided screen, save a register record of the requested type and submit its ID with your reasoning. Verify the next stage appears. |
| **Project → Risks** | Save inherent and residual ratings, assessment rationale and treatment. Request acceptance from a separate CRO. Sign in as that CRO, open **Assigned risk decisions**, and approve with conditions and a review date. Amend the risk to confirm that the earlier approval becomes superseded. |
| **Project → Controls / Assessments** | Save a control and its assessment. Link the relevant risk, evidence and finding using each saved record's ID. Reopen the register and check links in both directions. |
| **Project → Evidence** | Open a saved evidence record, select **Evidence attachments**, and upload a fictional PDF, image or UTF-8 text file. Record an owner assessment and verify the outcome, expiry and SHA-256 digest. Download and compare the file. Try the download as another account. |
| **Project → Remediation** | Save an action with a deadline, then **Assign and track remediation**. Select an IT Operations Manager username. As that account, open **Assigned remediation** and log progress. Reassign the action and check that the former assignee drops out of the current inbox. The project owner records overdue escalation in the assignment history. |
| **Project → Independent reviews** | Link implementation evidence to every action and mark the actions implemented. Delegate the finding package to a distinct reviewer. As that reviewer, inspect the package and submit a decision. As the owner, close only after independent verification. Test rejection before review and preserve reasons on closure or reopening. |
| **Project → Reports** | Download the current branded PDF and save a **Report snapshot**. Change the project, then download the snapshot again to confirm the earlier bytes remain unchanged. Register CSV and current PDFs are still available. |
| **Project → Lifecycle / Portfolio** | Mark a completed project for portfolio inclusion. Archive it with a reason, verify the edit is blocked and the downloads still work, then restore it. Restart BankGuard and check that progress and the portfolio entry return after sign-in. |

## Additive migrations and security review

- **v021** adds bounded evidence BLOBs, audit entries for owner assessment,
  and immutable PDF snapshots. Uploads accept PDF, PNG, JPEG and UTF-8 text
  with an extension and signature or encoding check. This is type validation
  rather than malware scanning. Files are served as attachments with generated
  names after owner authorisation and digest verification. Evidence expiry and
  a rejected owner assessment affect whether attachments can support
  independent verification. Reviewers see the attachment manifest in a
  delegated package and have no access to the raw files through that grant.
- **v022** adds archive and restore history. Archived projects retain reads
  and downloads, while ordinary edits, uploads, approvals and progress updates
  are blocked. Previously granted summary sharing can still be revoked.
- **v023** adds account-linked assignments and append-only assignment, progress
  and escalation events. The inbox shows the current assignee a minimal action
  summary. Reassignment revokes the earlier assignee's update rights. Project
  owners retain responsibility for the action status and links. Legacy free-text
  labels remain available. Linked assignee account IDs participate in
  segregation-of-duties and review-package freshness checks.
- **v024** adds project risk requests and decisions. Only the named CRO can
  decide. Conditions and a review date are mandatory for acceptance. An edit
  supersedes the approval and a passed review date marks it overdue.
- Sensitive mutations retain CSRF and session checks. Private records use
  project-scoped queries. The server remains bound to localhost. SQLite
  backups require the same confidentiality as the working application data.

## Verification and remaining release requirements

Java 17 validation passed all 137 Maven tests. The Chromium suite uses real browser sessions.
The browser walks all six categories, exercises the analyst, IT Operations,
Independent Reviewer and CRO boundaries, and checks a server restart. A
900-record fixture exercised register links, paging and history in 2.89 seconds on the test host. A copied
v020 database is upgraded twice and checked for preserved records, scenario
progress, integrity and foreign keys.

This build is suitable for review and owner acceptance testing. It still
needs deeper scenario content, in-project reattempt history, a complete
standalone vendor and AI inventory lifecycle, richer Business Analysis
traceability, and broader CRO trend and effectiveness drill-downs. Evidence
file assessment is owner-recorded, and independent review currently uses a
manifest for uploaded files. There is no malware scanner, app-level database
encryption, email notification, or automatic escalation delivery. The manual
covers the implemented paths. A clean Windows installation, Firefox, WebKit,
and assistive technology require separate acceptance.
