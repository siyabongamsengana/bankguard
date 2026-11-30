# BankGuard
### AI-Assisted Banking GRC & Business Analysis Learning Platform

**Version:** 1.4 integration candidate — Authentication & Access Control  
**Status:** Under verification (not released)  
**Industry Focus:** Banking and Financial Services  
**Specialisations:** Governance, Risk & Compliance (GRC) | IT Risk | Business Analysis | Information Security

---

> **v1.4 verification notice (30 November 2026):** The updated source compiles with
> Java 17, but the full Maven/JUnit suite has **not** been rerun successfully
> against this integration candidate. A previous run of the older tests recorded
> 111 tests, with 42 failures and 1 error, primarily due to calls to now-protected
> service methods without authenticated sessions. Six legacy test classes have
> since been adapted using *test-only* authenticated helpers, and new security
> regression tests have been added. Passing status must be confirmed by Maven
> before tagging v1.4. BankGuard remains a **local Java/SQLite application**,
> not a public web service.


## 1. About BankGuard

BankGuard is an AI-assisted Governance, Risk and Compliance (GRC) and Business Analysis learning project focused on technology risk management within the banking sector.

I started this project to gain practical experience in risk assessments, control testing, evidence management, remediation and management reporting, while strengthening my understanding of business systems.

I've been actively involved in the development process, from defining the project's objectives and business requirements to working on the Java implementation with AI assistance, testing functionality, identifying weaknesses and improving the system.

BankGuard uses **Ubuntu Digital Bank**, a fictional South African digital bank, to simulate realistic GRC responsibilities and demonstrate how business requirements can be translated into a working information system.

My goal is to continue developing my technical knowledge, strengthen my practical GRC and Business Analysis skills, and build a portfolio that reflects my learning and growth.

I welcome constructive feedback and guidance from experienced professionals as I continue improving the project.

## 2. Project Objectives

BankGuard has three main objectives.

### 2.1 Practical GRC Learning

To understand and practise responsibilities commonly associated with GRC and IT risk roles, including:

- Identifying and assessing technology risks.
- Evaluating security controls.
- Reviewing testing evidence.
- Documenting findings.
- Recommending corrective actions.
- Monitoring remediation.
- Understanding independent verification.
- Preparing management reports.

### 2.2 Business Analysis Development

To develop practical knowledge of how business problems are translated into information systems through:

- Business problem identification.
- Stakeholder analysis.
- Requirements gathering and documentation.
- Functional and non-functional requirements.
- Business process analysis.
- Business rules.
- Data modelling.
- System design and testing.

### 2.3 Career and Portfolio Development

To build a documented portfolio that demonstrates my initiative, learning process and developing understanding of banking GRC and Business Analysis.

BankGuard is also an opportunity to receive feedback from experienced professionals and improve my understanding of industry practices.

---

## 3. Business Problem

Within the fictional banking environment, technology risks, security controls, control assessments and corrective actions may be managed across separate spreadsheets and documents.

This can introduce several challenges.

| Business Challenge | Potential Impact |
|---|---|
| Fragmented risk information | Difficulty monitoring risks |
| Inconsistent documentation | Unreliable records |
| Missing evidence references | Difficulty supporting decisions |
| Unclear responsibilities | Weak accountability |
| Poor remediation tracking | Delayed corrective actions |
| Limited management reporting | Reduced visibility of significant issues |
| Incomplete decision history | Difficulty reviewing governance decisions |

### Proposed Solution

Develop a centralised GRC management system that supports structured risk information, security controls, findings, remediation, independent reviews and management reporting.

---

## 4. Current System Features

### 4.1 IT Risk Management

BankGuard includes an IT risk register.

**Capabilities:**

- Register and describe technology risks.
- Assess likelihood and impact.
- Calculate risk scores automatically.
- Assign risks to registered employees.
- Track risk statuses.
- Maintain selected ownership and status audit records.

**Risk scoring method:**

Risk Score = Likelihood × Impact

Both likelihood and impact use a scale of 1–5, producing scores between 1 and 25.

### 4.2 GRC Project Workspace

The system includes a workspace for organising different GRC learning activities.

Supported functions include:

- Creating GRC projects.
- Recording project tasks.
- Updating task statuses.
- Monitoring project progress.

Potential project categories include IT risk assessments, security control testing, PCI DSS compliance, third-party risk and AI governance.

### 4.3 Security Control Management

BankGuard allows security controls to be registered against identified risks.

**Capabilities:**

- Link controls to registered risks.
- Record control objectives.
- Assign control owners.
- Specify control frequency.
- Classify controls as Preventive, Detective or Corrective.
- View controls associated with a risk.

### 4.4 Control Testing and Evidence

The system supports documenting security control assessments.

**Capabilities:**

- Record testing procedures.
- Define assessment periods.
- Document observations and results.
- Record assessment conclusions.
- Register evidence descriptions and references.

Supported conclusions include:

- Not Tested.
- Effective.
- Ineffective.
- Inconclusive.

**Current limitation:** BankGuard stores evidence references and descriptions, rather than securely storing and validating actual evidence files.

### 4.5 Independent Assessment Reviews

BankGuard supports the review of recorded control assessments.

**Capabilities:**

- Record Approved or Rejected decisions.
- Require registered employee identifiers.
- Prevent an analyst from reviewing their own assessment.
- Require evidence references before approval.
- Document review notes and reasoning.
- Preserve review decisions.

These are application-level governance checks, not a substitute for authenticated user identities.

### 4.6 Findings Management

The Findings Register supports documenting weaknesses identified during control assessments.

**Capabilities:**

- Register findings.
- Link findings to existing assessments.
- Classify severity as Low, Medium, High or Critical.
- Assign finding owners.
- Set remediation deadlines.
- Track finding statuses.

### 4.7 Remediation Management

BankGuard supports tracking corrective actions against identified findings.

**Capabilities:**

- Register remediation actions.
- Assign corrective work to employees.
- Record due dates.
- Track action completion.
- Document completion evidence references.
- Prevent certain invalid changes after verification or closure.

### 4.8 Independent Remediation Verification

The system separates the completion of corrective work from its verification.

**Capabilities:**

- Record Verified or Rejected decisions.
- Require independent registered reviewers.
- Prevent finding owners and remediation assignees from verifying their own work.
- Require appropriate remediation conditions before successful verification.
- Preserve verification records and reasoning.

### 4.9 Formal Finding Closure

BankGuard includes business rules for formal finding closure.

Before closure, the system checks whether:

1. The finding exists and remains open.
2. Corrective actions have been registered.
3. Required corrective actions are completed.
4. Completion evidence references exist.
5. Successful independent verification has been recorded.
6. Written closure reasons have been provided.

The system preserves the closure record and updates the finding status.

### 4.10 Management Reporting — Version 1.3

Version 1.3 introduced a management reporting backend.

The system provides five reporting indicators:

| Indicator | Purpose |
|---|---|
| Total IT Risks | Monitor registered risks |
| High-Priority Findings | Identify unresolved High and Critical findings |
| Overdue Remediation | Identify incomplete corrective actions past their deadlines |
| Completed Actions | Monitor recorded remediation completion |
| Awaiting Verification | Identify completed remediation requiring successful independent verification |

Detailed reporting also provides information about:

- Finding severity and ownership.
- Finding status and deadlines.
- Overdue actions and responsible employees.
- Recorded control assessment conclusions.

The dashboard service can retrieve its summary and supporting records from one consistent SQLite read snapshot.

**The graphical web dashboard has not yet been implemented.**

---

## 5. Practical GRC Case Study

### Customer Account Takeover — Ubuntu Digital Bank

One of the practical scenarios explored through BankGuard is customer account takeover.

**Risk Reference:** R-001

**Initial Risk Assessment:**

| Factor | Rating |
|---|---|
| Likelihood | 3/5 |
| Impact | 5/5 |
| Risk Score | 15/25 |
| Proposed Treatment | Reduce |

The simulated assessment examined security controls including Multi-Factor Authentication, phishing awareness, suspicious-login monitoring and customer account recovery verification.

### Key Findings

Suspicious-login monitoring initially detected 18 of 20 simulated suspicious-login scenarios.

After a simulated improvement to detection rules, the control detected 20 of 20 scenarios.

A separate account recovery assessment involved four simulated scenarios, of which three passed and one failed.

The failed scenario identified a weakness involving insufficient customer identity verification.

### Governance Lessons

The exercise helped me understand the importance of:

- Documented risk assessment reasoning.
- Evidence-based control evaluations.
- Root-cause analysis.
- Corrective action ownership.
- Independent remediation verification.
- Formal closure decisions.
- Residual risk assessment.

**Read the full case study:**

[Customer Account Takeover — GRC Case Study](docs/grc/customer-account-takeover-case-study.md)

All scenarios and testing results are fictional.

---

## 6. Business Analysis Case Study

BankGuard is also a Business Analysis learning exercise.

The project explores how a fictional bank's business problems can be translated into functional requirements, business rules, system processes and technical components.

### Areas Explored

- Identifying the business problem.
- Defining system objectives.
- Identifying stakeholders.
- Documenting functional requirements.
- Defining non-functional requirements.
- Modelling the GRC process.
- Defining business rules.
- Designing data relationships.
- Testing expected system behaviour.

### Example Business Requirement

**Requirement:** The system must prevent formal finding closure when the required remediation and independent verification conditions have not been satisfied.

This requirement was translated into application validation, database operations and automated tests.

**Read the full case study:**

[BankGuard — Business Analysis Case Study](docs/business-analysis/bankguard-business-analysis.md)

---

## 7. System Architecture

BankGuard follows a layered application structure.

```text
              USER
               |
               v
       JAVA CONSOLE INTERFACE
               |
               v
          SERVICE LAYER
       Validation & Business Rules
               |
               v
        REPOSITORY LAYER
         Database Operations
               |
               v
         SQLITE DATABASE
```

### Models

Represent business records such as risks, controls, assessments, findings and management reports.

### Services

Apply validation and business rules.

### Repositories

Manage SQL queries, database access and record retrieval.

### SQL Resources

Store database instructions and migration definitions separately from Java source code.

### Console Interface

Provides access to selected GRC functions during backend development.

A web application is planned for a future development milestone.

---

## 8. Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Application logic |
| SQLite | Local database |
| JDBC | Database connectivity |
| SQL | Queries and database relationships |
| Maven | Build and dependency management |
| JUnit 4 | Automated testing |
| Git | Version control |
| GitHub | Project repository |
| VS Code | Development environment |

---

## 9. Automated Testing

BankGuard uses Maven and JUnit to test application functionality.

### Version 1.3 Test Results

**Latest local test results:**

| Metric | Result |
|---|---:|
| Total Tests | 83 |
| Passed | 83 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

The tests cover areas including:

- IT risk management.
- Risk and data validation.
- Control assessments.
- Evidence references.
- Independent reviews.
- Findings management.
- Remediation actions.
- Independent verification.
- Finding closure.
- Management reporting.

Automated tests use temporary SQLite databases to keep simulated test data separate from the normal application database.

**Important:** Passing automated tests does not mean the system is production-ready or independently security-assessed.

---

## 10. Installation and Running the Project

### Requirements

- Java 17 or newer.
- Apache Maven.
- A Java development environment such as VS Code.

### Clone the Repository

```bash
git clone https://github.com/siyabongamsengana/bankguard.git
```

### Open the Project

```bash
cd bankguard
```

### Compile

```bash
mvn clean compile
```

### Run Automated Tests

```bash
mvn clean test
```

### Start BankGuard

Open:

`src/main/java/com/bankguard/App.java`

Run the `main` method using your Java development environment.

The application currently uses a console interface and a local SQLite database.

---

## 11. Current Limitations

BankGuard is an educational prototype.

It is not designed or approved for use in a real banking environment.

Current limitations include:

- No authenticated user sessions.
- No comprehensive role-based access control.
- No secure evidence-file storage.
- No independent verification of evidence authenticity.
- No complete historical point-in-time reporting.
- No graphical web application.
- No production security assessment.
- No formal user acceptance testing with real banking stakeholders.

The system's management reports describe information recorded in its database, rather than independently validating the organisation's real-world control effectiveness.

---

## 12. Development Roadmap

### Completed Learning Milestones

**v1.0 — Core GRC Foundation**

Risk management, employee records, audit trails and GRC project workspace.

**v1.1 — Security Controls and Evidence**

Control registration, assessment testing, evidence references and independent assessment reviews.

**v1.2 — Findings and Remediation**

Findings management, corrective actions, independent remediation verification and formal finding closure.

**v1.3 — Management Reporting**

Management indicators, detailed reports and automated reporting tests.

### Planned Development

**v1.4 — Authentication and Access Control**

Introduce stronger user identity verification and role-based authorisation.

**Future — Web Application**

Develop a web-based interface for completing simulated GRC assignments and reviewing management information.

**Future — Practical GRC Learning Modules**

Explore additional scenarios involving:

- PCI DSS gap assessments.
- Third-party risk management.
- IT security compliance.
- AI governance.
- Audit evidence and remediation.

These features are planned and are not yet implemented.

---

## 13. My Involvement and AI Assistance

BankGuard is an **AI-assisted development project**.

I've been involved in defining the project's vision, identifying business problems, exploring system requirements, working through simulated GRC decisions, participating in the implementation process, testing functionality and evaluating improvements.

The Java implementation has relied substantially on AI assistance.

My primary objective is to strengthen my understanding of Governance, Risk and Compliance, Business Analysis and how technology can support organisational risk management.

The project is part of my learning journey rather than a claim of professional experience or independent development of every technical component.

---

## 14. Professional Development and Mentorship

I'm currently studying IT in Business Systems and have a strong interest in Governance, Risk and Compliance within the banking and financial services sector.

My interests include technology risk, information security, PCI DSS compliance and AI governance.

I'm using BankGuard to develop practical knowledge, strengthen my understanding of industry responsibilities and build a portfolio that demonstrates my learning.

I welcome constructive feedback from experienced GRC, IT risk, information security and Business Analysis professionals, particularly on:

- Risk assessment methodologies.
- Security control testing.
- Evidence evaluation.
- Governance and accountability.
- Business requirements and process analysis.
- Management reporting.
- How to make the project more realistic and professionally relevant.

I'm also interested in internship opportunities where I can continue learning and contribute under the guidance of experienced professionals.

---

## 15. Project Disclaimer

BankGuard is an independent, AI-assisted educational project.

Ubuntu Digital Bank is a fictional organisation.

All banking scenarios, employees, control-testing outcomes and sample evidence references are fictional.

BankGuard is not affiliated with any real financial institution and does not claim to provide certified compliance assessments or production-ready banking GRC services.

The project is intended to support learning, practical skills development and professional growth.
:::
