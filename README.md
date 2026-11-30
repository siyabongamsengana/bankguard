# 🛡️ BankGuard

### Banking Governance, Risk & Compliance and Business Analysis Learning Platform

**BankGuard** is an AI-assisted, locally hosted learning and portfolio platform for Governance, Risk and Compliance (GRC), IT risk and Business Analysis in banking and financial services.

The project combines business analysis, technology risk management, security controls and software development to demonstrate how organisations can manage risks, document evidence and maintain accountability.

> **Status:** Working educational prototype · active development  
> **Platform:** Local browser app and Java console interface  
> **Stack:** Java 17 · Maven · SQLite · HTML/CSS/JavaScript  
> **Verification:** 140 automated Java and HTTP tests passed. Chromium acceptance passed on 30 November 2026.\
> **Scope:** Fictional banking GRC and Business Analysis scenarios

---

## Quick start

1. Install Java 17 and Maven.
2. Clone this repository and open the project folder.
3. Run `mvn clean test` to verify the Java and HTTP tests.
4. Follow [Start BankGuard locally](START_WEB_APP.md) to launch the browser application at `http://127.0.0.1:8080`.

**Explore:** private learning projects and tasks, six guided GRC assignments, saved portfolio work, role-restricted risk workflows, CRO reporting, and owner-only branded PDF exports. The original Java console application remains available.

**Testing limits:** the Chromium run covered the original IT risk assignment and the new multi-stage PCI exercise. See the [v1.8 verification report](docs/grc-workspace-v1.8.md).

---

## Release acceptance update

The project workspace now includes third-party risk, AI governance and Business
Analysis registers, a linked requirements traceability matrix, earlier
simulation attempts, and file access scoped to a pending independent review.

See the [Windows launcher, feature inventory and acceptance checks](docs/release-acceptance.md).

## Acceptance-testing build

Current work adds secure local evidence attachments, dated PDF snapshots,
project archive and restoration, account-linked remediation, and CRO
acceptance of private project risks. The Learning dashboard lists six
register-backed scenarios and saved progress.

See the [Windows user guide and acceptance checklist](docs/final-development.md)
for setup, migration, security and remaining release requirements.

## Complete-platform development branch

The private workspace now offers six multi-stage scenarios. Each stage uses
saved register records and preserves the learner's submission and feedback.
Project owners can delegate an evidence package to an independent reviewer
and close or reopen a finding through a guarded, auditable workflow. The
dashboard displays private project metrics, and project registers export CSV
alongside the existing branded PDF. Bank-wide governance uses its existing roles.

See the [Windows guide, security model and validation results](docs/complete-platform.md).
This branch is ready for review as a development milestone.

## v1.8 structured GRC workspace

Open **My projects → Open GRC workspace** on a project you own. The workspace
has separate registers for scope, risks, controls, assessments, evidence,
findings, remediation and decisions. Entries support linked records,
register-specific fields, 32,000-character narratives, draft status and
revision history. Search by reference or keyword and filter by status within
each paginated register.

The guided **UDB-PCI-001** exercise follows a fictional payment-network
segmentation exception from scoping and evidence through escalation, a
conditional extension, an evidence request and an inconclusive retest. Stages
use saved register records. Submitted reasoning and offline rubric feedback
remain available after sign-out. The branded project PDF includes current
register entries, links and submitted simulation work.

Structured records stay in the owner's private project. The current development branch can share an explicit finding package with a named independent reviewer. Existing project
summaries, assignments, portfolio and bank-wide GRC roles retain their original
workflows. The exercise records a fictional decision and keeps the finding open
pending independent verification.

See the [v1.8 Windows guide, schema and test report](docs/grc-workspace-v1.8.md).

## 1. About BankGuard

BankGuard is a personal learning and portfolio project focused on developing practical skills in Governance, Risk and Compliance (GRC), IT Risk Management and Business Analysis.

The system uses **Ubuntu Digital Bank**, a fictional South African digital bank, to simulate realistic banking risk-management activities.

Through BankGuard, I aim to understand how organisations:

- Identify and assess technology risks.
- Implement and evaluate security controls.
- Perform control testing.
- Document evidence and findings.
- Manage corrective actions.
- Conduct independent reviews.
- Maintain accountability through audit records.
- Report risk information to management.

The platform also demonstrates how business requirements can be translated into working information systems.

**BankGuard is an educational prototype, not a production banking system.**

---

## 2. The Business Problem

Many organisations manage risks, controls, assessments and corrective actions using separate spreadsheets and documents.

This creates challenges such as:

| Business Challenge | Potential Impact |
|---|---|
| Fragmented risk information | Difficult risk monitoring |
| Missing evidence | Unsupported decisions |
| Unclear responsibilities | Weak accountability |
| Poor remediation tracking | Delayed corrective actions |
| Limited reporting | Reduced management visibility |
| Incomplete audit records | Difficulty reviewing previous decisions |

### Proposed Solution

BankGuard aims to centralise GRC information within a structured system that connects:

**Risks → Controls → Assessments → Evidence → Findings → Remediation → Verification → Closure**

The system applies business rules and role-based permissions to support accountability throughout the process.

---

## 3. System Architecture

BankGuard follows a layered architecture.

```text
              USER
               |
               v
       WEB / CONSOLE INTERFACE
               |
               v
     AUTHENTICATION & AUTHORISATION
               |
               v
           SERVICE LAYER
     Business Rules & Validation
               |
               v
         REPOSITORY LAYER
          JDBC / SQL Queries
               |
               v
         SQLITE DATABASE
```

### Architecture Components

| Component | Responsibility |
|---|---|
| Web Interface | Browser-based interaction |
| Console Interface | Original Java interface |
| Authentication | Employee identity verification |
| Authorisation | Role-based access control |
| Services | Business rules and validation |
| Repositories | Database operations |
| SQL Resources | Queries and database migrations |
| SQLite | Local data storage |

The web application builds on the existing Java backend rather than replacing it.

---

## 4. Core GRC Features

### 4.1 IT Risk Management

BankGuard includes a structured IT risk register.

**Features:**

- Register technology risks.
- Record risk descriptions.
- Assess likelihood and impact.
- Calculate risk scores automatically.
- Assign risk owners.
- Track risk statuses.
- Maintain selected audit records.

#### Risk Scoring

```text
Risk Score = Likelihood × Impact
```

Both likelihood and impact are rated from 1 to 5.

The resulting risk score ranges from **1 to 25**.

### 4.2 Security Control Management

The system supports registering controls against identified technology risks.

**Features:**

- Link controls to risks.
- Record control objectives.
- Assign control owners.
- Define control frequency.
- Classify controls as Preventive, Detective or Corrective.
- View controls linked to specific risks.

### 4.3 Control Testing

BankGuard allows authorised employees to document control assessments.

**Features:**

- Record testing procedures.
- Define assessment periods.
- Document observations.
- Record testing conclusions.
- Reference supporting evidence.

**Supported conclusions:**

- Not Tested
- Effective
- Ineffective
- Inconclusive

### 4.4 Evidence Management

BankGuard supports the documentation of evidence descriptions and references.

Evidence can be associated with relevant control-testing activities.

**Current limitation:** The system does not provide secure evidence-file storage or independently verify evidence authenticity.

### 4.5 Independent Assessment Reviews

The system supports independent review of recorded assessments.

**Governance Controls:**

- Approved and Rejected decisions.
- Reviewer identification.
- Evidence requirements for approval.
- Written review notes.
- Restrictions against self-review.
- Preservation of review decisions.

### 4.6 Findings Management

The Findings Register documents weaknesses identified during GRC assessments.

**Features:**

- Register findings.
- Link findings to assessments.
- Assign finding owners.
- Classify severity.
- Set remediation deadlines.
- Track finding statuses.

**Severity Levels:** Low, Medium, High and Critical.

### 4.7 Remediation Management

BankGuard supports corrective action tracking.

**Features:**

- Register remediation actions.
- Assign responsible employees.
- Set deadlines.
- Record completion.
- Document completion evidence.
- Track corrective action progress.

### 4.8 Independent Remediation Verification

The system separates corrective action completion from independent verification.

**Governance Rules:**

- Verify or reject remediation.
- Record verification reasoning.
- Prevent remediation assignees from verifying their own work.
- Prevent finding owners from verifying their own work.
- Preserve verification decisions.

### 4.9 Formal Finding Closure

Finding closure is subject to defined business rules.

Before closure, the system checks that:

1. The finding exists and is eligible for closure.
2. Required corrective actions exist.
3. Corrective actions have been completed.
4. Completion evidence references are available.
5. Successful independent verification has been recorded.
6. Written closure reasoning has been provided.

These checks support segregation of duties and accountability.

---

## 5. Authentication and Access Control

Version 1.4 introduced authentication and role-based authorisation.

### Security Features

- Employee accounts.
- Password hashing.
- Failed-login restrictions.
- Account lockout.
- Role-based permissions.
- Session expiration.
- Session revocation.
- Administrator account management.
- Security audit records.

### User Roles

| Role | Main Responsibilities |
|---|---|
| Risk Analyst | Risk assessments, control testing and evidence |
| IT Operations Manager | Remediation and corrective actions |
| Independent Reviewer | Assessment reviews and remediation verification |
| Internal Auditor | Read-only GRC oversight |
| Chief Risk Officer (CRO) | Governance decisions and management oversight |
| Administrator | Account and role management |

Access control is enforced in backend services.

The interface must not be treated as the only security boundary.

---

## 6. GRC Project Workspace

BankGuard includes backend functionality for organising GRC projects and tasks.

**Existing capabilities:**

- Create GRC projects.
- Register project tasks.
- Update task statuses.
- Monitor project progress.

### Project Categories

Examples of learning projects include:

| Project Category | Learning Objective |
|---|---|
| IT Risk Assessment | Identify and evaluate technology risks |
| PCI DSS Gap Analysis | Explore payment security requirements |
| Security Control Testing | Evaluate control effectiveness |
| Third-Party Risk | Assess supplier and vendor risks |
| AI Governance | Explore AI-related governance risks |
| Business Analysis | Document requirements and processes |

The browser workspace adds account ownership and guided learning activities.

---

## 7. Management Reporting

BankGuard includes an existing management reporting backend.

### Reporting Indicators

| Indicator | Purpose |
|---|---|
| Total IT Risks | Monitor registered technology risks |
| High-Priority Findings | Identify unresolved High and Critical findings |
| Overdue Remediation | Track incomplete corrective actions past their deadlines |
| Completed Actions | Monitor completed corrective work |
| Awaiting Verification | Identify actions requiring independent verification |

Reports also provide supporting information about finding ownership, severity, deadlines and assessment conclusions.

### Chief Risk Officer Dashboard

The CRO web dashboard presents:

- Overall risk exposure.
- High-priority risks and findings.
- Overdue remediation.
- Control-testing results.
- Remediation progress.
- Items awaiting governance decisions.

The dashboard builds on existing reporting and authorisation services.

---

## 8. BankGuard Web Application

BankGuard runs locally in a browser. The first administrator provisions employee
accounts in **People & access**. Each account has its own project workspace,
project tasks, guided assignments and private portfolio. Project owners can
share a read-only summary with a named account and revoke access. Only the
owner can download the project report.

The bank-wide GRC workspace uses separate role permissions for risk
registration, remediation, independent review and formal closure. The CRO
dashboard uses the existing management reporting service. The platform
showcase at `/showcase` describes the fictional case studies without accessing
private projects.

The six guided assignments use simulated evidence. Drafts and submissions are
saved locally. Feedback describes the rules applied to each response.
Completed projects can appear in the owner's portfolio and can be exported as
a branded PDF containing saved work and task progress.

---

## 9. Practical GRC Case Study

### Ubuntu Digital Bank — Customer Account Takeover

BankGuard's practical GRC work includes a fictional Customer Account Takeover scenario.

**Risk Reference:** R-001

| Factor | Result |
|---|---|
| Likelihood | 3/5 |
| Impact | 5/5 |
| Risk Score | 15/25 |
| Risk Treatment | Reduce |
| Initial Detection Results | 18/20 scenarios |
| Detection After Improvement | 20/20 scenarios |
| Account Recovery Testing | 3/4 scenarios passed |

### Controls Considered

- Multi-Factor Authentication (MFA).
- Phishing awareness.
- Suspicious-login monitoring.
- Customer account recovery verification.

### Lessons Learned

The exercise explored:

- Risk assessment reasoning.
- Evidence-based decisions.
- Root-cause analysis.
- Corrective action ownership.
- Independent verification.
- Residual risk.
- Formal closure requirements.

**Full Case Study:**

[Customer Account Takeover](docs/grc/customer-account-takeover-case-study.md)

All scenarios and testing results are fictional.

---

## 10. Business Analysis Case Study

BankGuard also serves as a practical Business Analysis project.

### Areas Explored

- Business problem identification.
- Stakeholder analysis.
- Requirements gathering.
- Functional requirements.
- Non-functional requirements.
- Business process analysis.
- Business rules.
- Data modelling.
- System design.
- Testing and validation.

### Example Business Requirement

> The system must prevent formal finding closure unless the required remediation and independent verification conditions have been satisfied.

This requirement was translated into validation rules, database operations and automated tests.

**Full Case Study:**

[BankGuard Business Analysis](docs/business%20analysis/bankguard-business-analysis.md)

---

## 11. Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Backend application logic |
| SQLite | Local database |
| JDBC | Database connectivity |
| SQL | Queries and migrations |
| Maven | Build management |
| JUnit 4 | Automated testing |
| HTML | Web structure |
| CSS | Styling and responsiveness |
| JavaScript | Browser interactions |
| Git | Version control |
| GitHub | Source code repository |
| VS Code | Development environment |

---

## 12. Installation and Testing

### Requirements

- Java 17 or newer.
- Apache Maven.
- VS Code or another Java development environment.

### Clone the Repository

```bash
git clone https://github.com/siyabongamsengana/bankguard.git
```

### Enter the Project

```bash
cd bankguard
```

### Compile the Project

```bash
mvn clean compile
```

### Run Automated Tests

```bash
mvn clean test
```

### Run the Console Application

Run the `com.bankguard.App` main class.

### Run the Web Application

From the project root, compile the web application and copy its runtime dependencies:

```sh
mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies -DincludeScope=runtime
java -cp "target/classes:target/dependency/*" com.bankguard.web.WebApp
```

On Windows PowerShell, use `target/classes;target/dependency/*` as the quoted
classpath. Open <http://127.0.0.1:8080> and create the first administrator on a
fresh database. Back up any existing SQLite database before starting the upgrade.
See [Start BankGuard locally](START_WEB_APP.md) for database and browser-test setup.

### Verification of the web integration

On 30 November 2026, all 128 Maven tests passed with Java 17 on the web integration branch. Chromium acceptance
covered browser onboarding, login and logout, project and task progress,
the IT risk assignment, portfolio selection, the GRC workflow, CRO reporting,
and access denials across roles and project owners. The PDF download contained
the original BankGuard logo bytes, and Poppler extracted the expected text and
page numbering. A disposable copy of a database created by `main` passed two
consecutive upgrades and SQLite integrity and foreign-key checks.

See [release notes](docs/web-integration-release.md) and the
[verification report](docs/web-integration-verification.md) for tested scope
and remaining limitations.

---

## 13. Current Limitations

BankGuard remains an educational prototype.

Current limitations include:

- No secure evidence-file storage.
- No independent verification of evidence authenticity.
- Existing unowned project records remain accessible through the authorised console workflow.
- Project sharing covers summaries and stays within the local application.
- No production security assessment.
- No formal user acceptance testing with real banking stakeholders.
- No certification as a compliance assessment platform.

BankGuard must not be treated as production-ready financial services software.

---

## 14. My Involvement and AI Assistance

BankGuard is an **AI-assisted development project**.

I have been involved in:

- Identifying the business problem.
- Defining project objectives.
- Gathering and documenting requirements.
- Designing GRC workflows.
- Exploring system architecture.
- Working through risk-management scenarios.
- Testing application functionality.
- Reviewing failures and improvements.
- Planning further development.

AI tools have contributed substantially to the implementation of the Java and web application code.

My objective is to improve my understanding of GRC, IT Risk Management, Business Analysis and how technology can support organisational decision-making.

I welcome constructive feedback from professionals working in banking GRC, technology risk, information security and Business Analysis.

---

## 15. Disclaimer

BankGuard is an independent educational and portfolio project.

**Ubuntu Digital Bank is a fictional organisation.**

All employees, banking scenarios, control-testing results and sample evidence references are fictional.

BankGuard is not affiliated with any real financial institution.

The system does not claim to provide certified PCI DSS, ISO 27001 or AI governance assessments.

It is intended for learning, experimentation and professional development.
