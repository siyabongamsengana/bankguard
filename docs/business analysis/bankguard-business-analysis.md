# BUSINESS ANALYSIS CASE STUDY
## BankGuard — GRC Management System

**Project:** BankGuard  
**Industry:** Banking and Financial Services  
**Discipline:** Business Analysis and Business Systems  
**Project Type:** AI-Assisted Learning and Development Project  
**Current Version:** v1.3

---

## 1. Executive Summary

BankGuard is an AI-assisted GRC and Business Analysis learning project I initiated to strengthen my understanding of technology risk management and information systems within the banking sector.

The project addresses a fictional business problem involving the management of IT risks, security controls, evidence, findings and corrective actions.

The proposed solution is a centralised GRC management platform that supports structured information management, accountability, independent reviews and reporting.

My involvement has included exploring business problems, defining requirements, working through business rules, guiding software implementation with AI assistance, running automated tests and evaluating system improvements.

**Key learning objective:** Understand how organisational needs can be translated into system requirements, business processes and working software.

---

## 2. Business Background

Banks depend on technology to deliver services, manage customer information and process transactions.

These systems introduce risks that organisations need to identify, assess, monitor and manage.

Governance, Risk and Compliance functions support these activities through documented controls, evidence, policies, responsibilities and management oversight.

BankGuard uses Ubuntu Digital Bank, a fictional financial institution, to explore these responsibilities.

---

## 3. Business Problem Statement

In the fictional banking environment, risks, control assessments and corrective actions may be recorded across multiple spreadsheets and documents.

This creates challenges with information management, consistency and accountability.

### 3.1 Identified Business Problems

| Business Problem | Possible Consequence |
|---|---|
| Separate spreadsheets and documents | Information becomes difficult to locate |
| Inconsistent risk records | Unreliable management information |
| Missing evidence references | Difficulty supporting decisions |
| Unclear risk ownership | Weak accountability |
| Poor remediation tracking | Corrective actions may remain overdue |
| Limited reporting | Management lacks visibility of important risks |
| Incomplete decision history | Difficulty reviewing previous decisions |

### 3.2 Business Impact

Without a structured system, the fictional bank could experience delays in identifying weaknesses, following up on corrective actions and preparing management reports.

This may reduce the effectiveness of its risk management processes.

---

## 4. Proposed Business Solution

Develop a centralised GRC management system that allows relevant users to register risks, document security controls, conduct assessments, manage findings and monitor corrective actions.

### 4.1 Business Objective

To improve the consistency, traceability and organisation of technology risk information within a simulated banking environment.

### 4.2 Specific Objectives

1. Centralise IT risk information.
2. Improve accountability for risk ownership.
3. Support structured control assessments.
4. Preserve evidence references and review decisions.
5. Track findings and remediation activities.
6. Support independent verification.
7. Provide management with useful reporting information.

---

## 5. Stakeholder Analysis

Different stakeholders require different information and system functions.

| Stakeholder | Responsibility | System Requirement |
|---|---|---|
| Risk Analyst | Identify and assess risks | Risk register and assessment functions |
| IT Operations Manager | Manage corrective actions | Remediation tracking |
| GRC Reviewer | Review assessment and remediation evidence | Independent review functions |
| Chief Risk Officer | Monitor the organisation's risk position | Management reporting |
| Internal Auditor | Examine evidence and decision records | Audit history and evidence access |
| Business Analyst | Analyse requirements and processes | Requirements and workflow documentation |

These stakeholders are fictional roles used for requirements analysis, not individuals interviewed during an actual banking project.

---

## 6. Functional Requirements

Functional requirements describe what the system must do.

| ID | Requirement | Purpose |
|---|---|---|
| FR-01 | Register IT risks | Maintain a structured risk register |
| FR-02 | Calculate risk scores | Support consistent risk assessment |
| FR-03 | Assign risk owners | Establish responsibility |
| FR-04 | Register security controls | Document risk mitigation measures |
| FR-05 | Record control assessments | Evaluate security controls |
| FR-06 | Store evidence references | Support assessment conclusions |
| FR-07 | Support independent assessment reviews | Improve governance |
| FR-08 | Register findings | Document identified weaknesses |
| FR-09 | Assign corrective actions | Track remediation responsibilities |
| FR-10 | Verify corrective work independently | Support reliable closure decisions |
| FR-11 | Record formal finding closures | Preserve governance decisions |
| FR-12 | Generate management reports | Support management oversight |

### Example: FR-02 — Risk Scoring

The system must automatically calculate the risk score using:

Risk Score = Likelihood × Impact

Likelihood and impact must each be between 1 and 5.

### Example: FR-11 — Finding Closure

The system must check the required remediation and independent verification conditions before allowing a finding to be formally closed.

---

## 7. Non-Functional Requirements

Non-functional requirements describe how the system should operate.

### 7.1 Security

The future system should authenticate users and restrict access according to their responsibilities.

**Current limitation:** The educational prototype does not yet provide proper authentication and role-based access control.

### 7.2 Data Integrity

The system should protect relationships between risks, controls, assessments, findings and corrective actions.

### 7.3 Reliability

Related database changes should be saved consistently using transactions.

### 7.4 Auditability

Important decisions should preserve relevant identifiers, timestamps and supporting reasons.

### 7.5 Maintainability

The application should separate business rules, database operations and user-interface functionality.

### 7.6 Usability

The future web application should provide clear workflows that help users perform their responsibilities efficiently.

---

## 8. Business Process Analysis

Business Process Analysis helps identify the activities required to achieve a business objective.

### 8.1 Proposed GRC Workflow

**Step 1 — Identify Risk**

A technology risk is identified and documented.

**Step 2 — Assess Risk**

Likelihood and impact are evaluated.

**Step 3 — Assign Ownership**

A responsible employee is assigned.

**Step 4 — Register Controls**

Security controls intended to manage the risk are documented.

**Step 5 — Test Controls**

Control-testing procedures and results are recorded.

**Step 6 — Review Evidence**

The assessment and supporting evidence references are independently reviewed.

**Step 7 — Register Findings**

Identified weaknesses are recorded and classified.

**Step 8 — Assign Remediation**

Corrective actions are assigned to responsible employees.

**Step 9 — Complete Corrective Work**

The assigned employee records completion and supporting evidence references.

**Step 10 — Independently Verify**

A reviewer evaluates the corrective work.

**Step 11 — Formally Close Finding**

Closure is documented when the required conditions have been satisfied.

**Step 12 — Report to Management**

Management receives information about risks, findings and outstanding actions.

### 8.2 Important Decision Points

- Was a weakness identified during the control assessment?
- Is the supporting evidence sufficient?
- Has corrective work been completed?
- Was the corrective work independently verified?
- Have the requirements for formal closure been met?

The system should help users follow the process and apply appropriate business rules.

---

## 9. Business Rules

Business rules define conditions that the system must enforce.

| ID | Rule |
|---|---|
| BR-01 | Likelihood must be between 1 and 5 |
| BR-02 | Impact must be between 1 and 5 |
| BR-03 | Controls must be linked to existing risks |
| BR-04 | Findings must reference valid control assessments |
| BR-05 | Reviewers must not review their own assessments |
| BR-06 | Findings require remediation before closure |
| BR-07 | Successful independent verification is required for closure |
| BR-08 | Completed actions must not be counted as overdue |
| BR-09 | Unresolved High and Critical findings must appear in priority reports |
| BR-10 | New remediation actions must be blocked after successful verification or closure |
| BR-11 | Management report totals should agree with their supporting detailed records |

These rules help support data integrity, consistency and accountability.

---

## 10. System Architecture

BankGuard follows a layered architecture.

### 10.1 System Layers

**Console Interface → Services → Repositories → SQLite Database**

### 10.2 Models

Models represent application records such as risks, controls, findings, employees and management reports.

### 10.3 Services

Services apply application validation and business rules.

### 10.4 Repositories

Repositories manage database operations, record retrieval and SQL queries.

### 10.5 Database

SQLite stores application records and maintains relationships through database constraints.

### 10.6 User Interface

The current application uses a Java console interface.

A web application is planned for future development.

---

## 11. Data Requirements

The system requires structured records for:

- Employees.
- IT risks.
- Risk ownership.
- Security controls.
- Control assessments.
- Evidence references.
- Independent reviews.
- Findings.
- Remediation actions.
- Verification decisions.
- Closure records.

### Example Data Relationship

One risk may have several security controls.

One control may have several assessments.

One assessment may identify multiple findings.

One finding may have multiple corrective actions.

These relationships support the organisation and traceability of risk management information.

---

## 12. Management Reporting — Version 1.3

Version 1.3 introduces reporting functionality intended to support management oversight.

### 12.1 Management Indicators

| Indicator | Business Purpose |
|---|---|
| Total IT Risks | Understand the size of the risk register |
| High-Priority Findings | Identify significant unresolved weaknesses |
| Overdue Actions | Identify corrective work requiring attention |
| Completed Actions | Monitor recorded remediation progress |
| Awaiting Verification | Identify completed work that still needs independent review |

### 12.2 Detailed Reports

The system can retrieve:

- High and Critical findings.
- Finding ownership information.
- Overdue remediation actions.
- Responsible employees.
- Remediation deadlines.
- Latest recorded control assessment conclusions.

### 12.3 Business Value

These reports are intended to help management understand the recorded risk position, identify outstanding corrective work and support prioritisation.

The current version provides backend reporting data rather than a graphical web dashboard.

---

## 13. Testing and Validation

BankGuard uses JUnit and Maven to test application functionality.

### 13.1 Testing Results

**Version:** v1.3

| Testing Indicator | Result |
|---|---:|
| Automated Tests | 83 |
| Passed | 83 |
| Failed | 0 |
| Errors | 0 |
| Skipped | 0 |

### 13.2 Areas Tested

- Risk registration and scoring.
- Control assessment functionality.
- Evidence references.
- Independent assessment reviews.
- Findings management.
- Remediation actions.
- Independent remediation verification.
- Formal finding closure.
- Management reporting.

### 13.3 Testing Limitations

Passing automated tests demonstrates that selected functions behave as expected.

It does not replace:

- User acceptance testing.
- Professional security assessments.
- Real banking stakeholder validation.
- Production performance testing.
- Independent review of GRC methodology.

---

## 14. My Involvement in Development

BankGuard is an AI-assisted project.

My involvement has included defining the project vision, exploring business problems, identifying requirements, working through simulated GRC decisions, participating in the implementation process, running automated tests and evaluating system improvements.

The Java implementation has relied substantially on AI assistance.

My purpose is to develop practical GRC and Business Analysis knowledge while improving my understanding of how information systems support business processes.

---

## 15. Key Lessons Learned

### 15.1 Understand the Business Problem First

Before developing a feature, I need to understand the problem the feature is intended to solve.

### 15.2 Requirements Guide Development

Clear requirements help determine what the system must do.

### 15.3 Business Rules Support Governance

A system should enforce appropriate conditions instead of relying entirely on users remembering procedures.

### 15.4 Data Relationships Matter

Information needs to be linked correctly to support reliable decision-making.

### 15.5 Testing Supports Quality

Automated tests help identify problems and confirm expected behaviour, but cannot prove that a system is suitable for production.

### 15.6 Systems Must Support Accountability

A GRC platform should do more than store information. It should support responsibility, evidence and documented decisions.

---

## 16. Future Development

Planned improvements include:

1. User authentication.
2. Role-based access control.
3. Improved evidence management.
4. A web-based user interface.
5. Formal Business Analysis process diagrams.
6. Use cases and acceptance criteria.
7. User acceptance testing.
8. Additional GRC learning modules.

---

## 17. Professional Development and Mentorship

I am developing BankGuard to strengthen my knowledge of banking GRC, technology risk and Business Analysis.

I would appreciate constructive feedback from experienced professionals on requirements gathering, process analysis, risk management workflows, governance controls and how the project could better reflect industry practice.

---

## 18. Project Disclosure

BankGuard is an independent, AI-assisted learning project.

All business scenarios, stakeholders and banking records are fictional.

The project does not represent commissioned work for a financial institution or professional employment experience.

It is intended to demonstrate my initiative, developing knowledge and practical learning in Governance, Risk and Compliance, Business Analysis and information systems.
:::