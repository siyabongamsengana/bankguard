# 🛡️ BankGuard

### Banking Governance, Risk & Compliance and Business Analysis Learning Platform

**BankGuard** is an AI-assisted educational platform designed to simulate Governance, Risk and Compliance (GRC) activities within the banking and financial services sector.

The project combines business analysis, technology risk management, security controls and software development to demonstrate how organisations can manage risks, document evidence and maintain accountability.

> **Project Status:** Active Development  
> **Backend:** v1.4 — Implemented and tested  
> **Web Application:** v1.5 — In Development  
> **Industry Focus:** Banking and Financial Services  
> **Environment:** Local Java and SQLite Application

---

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

The web version is being developed to support personal project workspaces and structured learning activities.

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

A dedicated CRO web dashboard is planned to present:

- Overall risk exposure.
- High-priority risks and findings.
- Overdue remediation.
- Control-testing results.
- Remediation progress.
- Items awaiting governance decisions.

The dashboard will build on existing reporting and authorisation services.

---

## 8. BankGuard Web Application

**Version:** 1.5  
**Status:** In Development

BankGuard is being extended into a local browser-based application.

### Design Direction

The web interface follows a minimalist banking-software design.

**Design Principles:**

- Deep navy and muted gold branding.
- Original BankGuard shield logo.
- Clean typography.
- Structured navigation.
- Responsive layouts.
- Readable tables.
- Smooth, subtle animations.
- Reduced-motion accessibility support.

### Web Development Objectives

#### Account Management

Allow the first administrator to create an account through a protected browser setup process.

Subsequent accounts and permissions will be managed through authorised administrative workflows.

#### Personal Workspace

Allow users to:

- Create GRC projects.
- Manage tasks.
- Document assessments.
- Track progress.
- Organise practical learning activities.

#### Role-Based Workspaces

Develop interfaces for:

- Risk Analysts
- IT Operations Managers
- Independent Reviewers
- Internal Auditors
- Chief Risk Officers
- Administrators

#### Portfolio Showcase

Allow selected fictional case studies and completed learning projects to be presented professionally without exposing private account data.

#### Future Learning Modules

Planned areas include:

- PCI DSS compliance.
- IT security risk.
- Third-party risk management.
- AI governance.
- Business requirements and process analysis.

These objectives do not all represent completed or fully tested functionality.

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

[BankGuard Business Analysis](docs/business-analysis/bankguard-business-analysis.md)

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

For the v1.5 web development build, run:

```text
com.bankguard.web.WebApp
```

Then open:

```text
http://127.0.0.1:8080
```

The web application is intended to run locally on the user's computer.

### Testing Status

**v1.4 Backend**

The automated test suite and GitHub checks were reported passing before merging into the main branch.

**v1.5 Web**

Development and integration testing are ongoing.

Full browser onboarding, role-based acceptance testing and end-to-end web workflows still require verification.

---

## 13. Development Roadmap

| Version | Milestone | Status |
|---|---|---|
| v1.0 | Risk management and GRC projects | Implemented |
| v1.1 | Security controls and evidence | Implemented |
| v1.2 | Findings, remediation and verification | Implemented |
| v1.3 | Management reporting | Implemented |
| v1.4 | Authentication, RBAC and sessions | Merged |
| v1.5 | Local browser interface | In Development |
| Future | Browser account creation and personal workspaces | Planned / In Progress |
| Future | Dedicated CRO dashboard | Planned |
| Future | PCI DSS learning modules | Planned |
| Future | Third-party risk and AI governance | Planned |

---

## 14. Current Limitations

BankGuard remains an educational prototype.

Current limitations include:

- No secure evidence-file storage.
- No independent verification of evidence authenticity.
- Incomplete web onboarding and acceptance testing.
- No production security assessment.
- No formal user acceptance testing with real banking stakeholders.
- No certification as a compliance assessment platform.

BankGuard must not be treated as production-ready financial services software.

---

## 15. My Involvement and AI Assistance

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

## 16. Disclaimer

BankGuard is an independent educational and portfolio project.

**Ubuntu Digital Bank is a fictional organisation.**

All employees, banking scenarios, control-testing results and sample evidence references are fictional.

BankGuard is not affiliated with any real financial institution.

The system does not claim to provide certified PCI DSS, ISO 27001 or AI governance assessments.

It is intended for learning, experimentation and professional development.
