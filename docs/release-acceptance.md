# BankGuard release acceptance build

## Windows installation

Extract the source ZIP beside your previous installation. Install a Java 17
JDK and Apache Maven, and confirm `java -version` and `mvn -version` in a
fresh PowerShell terminal. Open the directory containing `pom.xml` in VS Code.

From the project root, run:

```powershell
.\Start-BankGuard.ps1
```

The launcher compiles and copies dependencies on first use, then starts the
compiled application on later launches. Use a new extraction for a new
release. If you edit source files locally, run the build command below to
refresh the compiled copy.

If local script execution is restricted, run the commands directly:

```powershell
mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies "-DincludeScope=runtime"
java -cp "target/classes;target/dependency/*" com.bankguard.web.WebApp
```

Open <http://127.0.0.1:8080>. Keep the terminal open. Press Ctrl+C to stop.
The [existing setup and workflow guide](final-development.md) explains first
administrator setup, role provisioning, backup, recovery and the project
governance workflows.

The default local database is `bankguard.db` in the project working
directory. Stop BankGuard before copying it. Preserve the original copy
and test the new version against a separate backup. Pass
`"-Dbankguard.db.url=jdbc:sqlite:C:/path/to/copy.db"` before `-cp` to
select that copy. For recovery, restore the earlier backup into a separate
folder and start the earlier app there. Only dependency installation
requires network access. PowerShell and clean Windows execution were
unavailable on the verification host.

## Feature inventory and acceptance checklist

| Area | Working workflow and what to verify |
| --- | --- |
| Accounts and bank-wide GRC | Onboard a new administrator, provision Analyst, IT Operations, Independent Reviewer and CRO accounts. Check that roles route to the appropriate bank-wide workspace and that other users cannot edit private projects. |
| Core private registers | Create risks, controls, assessments, evidence, findings, remediation and decisions. Link records by ID, search and filter, reopen records and check revision history. |
| Third parties | Open **Third parties** from a private project. Register a fictional provider, document services and dependencies, store ratings and due dates, and link due-diligence evidence, risks, findings and actions. Advance through monitoring and record offboarding. |
| AI systems | Open **AI systems**. Register a fictional fraud model, document purpose, data sources, ownership, privacy, fairness, security and monitoring. Link controls, test evidence and findings. Retain retirement in history. The register supports governance documentation without asserting ISO certification. |
| Business Analysis | Create objectives and stakeholders, record functional or non-functional requirements and acceptance criteria, then add change requests and acceptance tests. Link them to the requirement. Open **Traceability** and check that objectives, implementation and testing are represented by the links. Missing links display as **Unlinked**. |
| Learning and attempts | Choose a project and scenario from **Learning**. Complete deliverables and submit reasoning at each stage. After finishing, select **Start another attempt**. Expand **Earlier simulation attempts**, which includes submitted answers, feedback and record snapshots. Start the next attempt in the same project. For a new PCI finding on a reattempt, use **UDB-PCI-001-R** followed by a number. |
| Evidence and independent review | Upload a fictional file to a linked evidence record. The owner can record an assessment and see expiry and SHA-256. Delegate a finding package to an independent reviewer. Only that reviewer can use the package-file link while review is pending. Confirm unrelated file IDs and access after decision or withdrawal are denied. |
| Governance and reporting | Verify CRO acceptance, remediation assignment, independent verification, governed closure, archiving and restoration. Download the current branded PDF, a dated PDF snapshot and a register CSV. Specialised details and earlier attempts appear in the PDF. CSV uses common register columns. |
| Portfolio and restart | Include a completed project in the private portfolio. Sign out, restart the server, sign in and verify saved progress, portfolio and previous work. |

## Migration and security review

- **v025** adds typed domain metadata to existing project records using
  composite foreign keys. The original workspace records, links and revisions
  remain authoritative.
- **v026** adds explicit review-to-file grants. Download requires the assigned
  reviewer, active reviewer role, a pending decision and a non-archived
  project. Earlier requests have no automatic file grants. Withdraw and
  re-request if a pending legacy package needs new delegation.
- **v027** adds attempt history. Finishing and restarting an attempt copies
  its responses, feedback and record snapshots before clearing the active
  submission slots, within one transaction. Existing progress is untouched
  until the learner explicitly starts another attempt.
- Owner and delegated downloads recheck SHA-256. A matching hash detects
  changes to the stored bytes. It cannot establish authenticity. Attachments
  use generated names and are served as downloads. Malware scanning and
  SQLite encryption remain unavailable. Protect backups accordingly.

## Verified on the development host

- Java 17 Maven ran **140 tests**, including permissions, replay of an attempt,
  scoped reviewer downloads and specialised register isolation.
- Chromium acceptance ran the six learning categories, PCI from account
  provisioning through portfolio and restart, the three specialised workflows,
  the reviewer download boundaries, and an in-project reattempt.
- Copied a seeded v024 database, upgraded it twice through v027, checked
  retained scope and response records, and verified SQLite integrity and
  foreign keys. The original checksum remained unchanged.
- The 900-record service fixture took **4.04 s**. A second disposable fixture
  wrote 300 linked domain records in **1.297 s**. Linked detail, a filtered
  vendor page and a 100-row AI CSV took **0.031 s** together. These are
  single-host measurements from synthetic data.

## Merge readiness

This build is suitable for owner acceptance. Longer scenario pathways,
formal approval gates specific to vendor and AI lifecycle changes, structured
requirements prioritisation rules, richer CRO trend and operational exposure
drill-downs, and specialised CSV columns remain open. The draft also needs
clean Windows, Firefox, WebKit and assistive-technology acceptance. Retain the
draft until the required acceptance checks and remaining release work are
complete.
