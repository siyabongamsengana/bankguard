# 🛡️ BankGuard

### Governance, Risk & Compliance | IT Risk Management | Business Analysis

**A practical learning environment for exploring Governance, Risk and Compliance through simulated banking scenarios.**

BankGuard is a personal project I'm developing to improve my understanding of Governance, Risk and Compliance (GRC), IT Risk Management and Business Analysis.

As an IT in Business Systems student with an interest in banking GRC, I wanted a way to apply what I'm learning beyond textbooks and theoretical exercises.

BankGuard is my attempt at creating that environment.

The application allows users to practise identifying risks, assessing controls, reviewing evidence, documenting findings and making risk-management decisions within a fictional banking environment.

**BankGuard is free to explore and can be run locally on your computer.**

> **Project status:** Working educational prototype — actively being developed  
> **Technology:** Java 17, SQLite, Maven, HTML, CSS and JavaScript  
> **Environment:** Locally hosted web application  
> **Primary use:** Practical GRC learning and simulation  
> **Fictional organisation:** Ubuntu Digital Bank

---

## 1. About BankGuard

BankGuard was created around a simple question:

**How can I gain practical experience applying GRC concepts while I'm still learning?**

Reading about risks, controls, compliance and governance is important, but I also wanted to understand how those concepts connect in practice.

For example:

- How does a GRC analyst identify and assess a risk?
- What evidence supports a risk assessment?
- How do we determine whether a security control is effective?
- What happens when a control fails?
- Who is responsible for remediation?
- When should a risk be escalated?
- What evidence is required before closing a finding?
- How are decisions documented for accountability?

BankGuard allows me to explore these questions through fictional scenarios and structured GRC workflows.

The project combines my interests in Business Systems, technology risk, banking and software development.

It is also an ongoing opportunity for me to learn from mistakes, understand system requirements and improve my technical skills.

---

## 2. Who Can Use BankGuard?

BankGuard is intended for people who are learning about:

- Governance, Risk and Compliance (GRC).
- IT Risk Management.
- Information Security Governance.
- Banking and Financial Services Risk.
- PCI DSS.
- Security Control Testing.
- Third-Party Risk Management.
- AI Governance.
- Business Analysis.

You don't need professional GRC experience to explore the beginner simulations.

The goal is to provide a place where learners can practise concepts, make decisions and develop their understanding.

**You are welcome to download BankGuard from this repository and try it on your own computer.**

The application runs locally and does not require a paid cloud service or paid AI subscription.

---

## 3. What Can You Do With BankGuard?

### Risk Management

Create and document simulated technology risks.

Features include:

- Risk identification.
- Risk descriptions.
- Likelihood and impact assessments.
- Inherent and residual risk ratings.
- Risk ownership.
- Risk treatment recommendations.
- Supporting evidence.
- Assessment history.

Risk scoring uses a 5 × 5 model:

**Risk Score = Likelihood × Impact**

A risk score is only one part of an assessment. Users are encouraged to consider the evidence and explain the reasoning behind their decisions.

### Security Controls and Testing

Practise evaluating whether controls are appropriately designed and operating effectively.

Users can:

- Register security controls.
- Link controls to risks.
- Document control assessments.
- Record testing procedures.
- Review simulated results.
- Identify exceptions.
- Record findings.
- Recommend corrective actions.

### Evidence Management

BankGuard provides a structured place for documenting evidence.

The development version supports:

- Evidence records and references.
- Local file attachments.
- Links between evidence and assessments.
- Evidence review notes.
- SHA-256 file integrity checks.
- Evidence expiry tracking.
- Controlled access to relevant evidence.

A matching file hash confirms byte integrity against the recorded digest; it does not establish that evidence is authentic or reliable.

### Findings and Remediation

Users can document weaknesses identified during an assessment and track corrective actions.

This includes:

- Findings registration.
- Severity assessments.
- Root-cause documentation.
- Remediation recommendations.
- Assigned responsibility.
- Target dates.
- Progress tracking.
- Overdue actions.
- Escalation records.
- Independent verification.
- Controlled finding closure.

The aim is to demonstrate why accountability, supporting evidence and proper documentation matter in GRC.

### Governance and Approvals

BankGuard includes simulated organisational roles such as:

- GRC Analyst.
- IT Operations Manager.
- Independent Reviewer.
- Chief Risk Officer (CRO).
- Internal Auditor.
- Administrator.

The application uses role-based access controls to support separation of duties.

For example, the person responsible for implementing remediation should not automatically be the person approving its effectiveness.

---

## 4. Guided GRC Simulations

One of BankGuard's main learning features is its **Guided Simulation** environment.

Instead of only reading about GRC concepts, users work through fictional banking situations.

A simulation may provide:

1. A fictional workplace scenario.
2. Background information.
3. Supporting evidence.
4. An assessment task.
5. A required GRC record.
6. A decision or written explanation.
7. Learning feedback.
8. The next stage of the scenario.

Users complete assignments using the same registers found in the GRC workspace.

Progress and submitted responses can be saved and revisited.

Completed simulations can also be repeated while preserving previous attempt history.

### Available Learning Areas

| Learning Area | What You Practise |
|---|---|
| IT Risk Management | Identifying risks, assessing exposure and recommending treatments |
| PCI DSS Gap Analysis | Reviewing payment-security controls and documenting potential compliance gaps |
| Security Control Testing | Evaluating control performance and supporting evidence |
| Third-Party Risk Management | Assessing fictional vendors and their associated risks |
| AI Governance | Documenting AI-related risks, controls and monitoring |
| Business Analysis | Analysing business problems, requirements and acceptance criteria |

The simulations are fictional and intended for educational practice.

Some learning pathways are more developed than others, and scenario content continues to improve.

### Beginner, Intermediate and Advanced Learning

BankGuard is being developed to support progressive learning.

The intention is to allow beginners to start with straightforward assignments and gradually work towards situations requiring more independent judgement.

The current scenario library includes guided multi-stage exercises. More extensive pathways remain part of ongoing development.

---

## 5. Example: Customer Account Recovery Risk Assessment

One of my practical learning exercises involved assessing customer account recovery risk at Ubuntu Digital Bank.

### Scenario

A fictional service desk memo reported that, out of 240 account recovery requests, two passed initial triage despite incomplete identity verification.

The exercise required identifying the potential risk and assessing its likelihood and impact.

### Risk Identified

**Risk:** Unauthorised Customer Account Recovery

**Potential consequences:**

- Unauthorised account access.
- Financial loss.
- Exposure of customer information.
- Customer complaints.
- Reputational damage.

### Preliminary Risk Assessment

| Assessment | Rating |
|---|---|
| Inherent Likelihood | 3/5 |
| Inherent Impact | 4/5 |
| Inherent Risk Score | 12/25 |
| Proposed Treatment | Reduce |
| Residual Risk | Not yet assessed |

These are provisional ratings used for learning, not conclusions established by the fictional memo alone.

The scenario does not establish that an account takeover actually occurred.

### What I Learned

One of the things this exercise taught me is that assigning a risk score requires more than looking at numbers.

My initial assessment focused too heavily on the small number of reported exceptions.

Through reviewing the scenario, I began to understand the importance of distinguishing between observed control exceptions, the likelihood of a future risk event and its potential business impact.

I also learned that:

- Risk assessments require clear reasoning.
- Evidence should support conclusions.
- Assumptions should not be presented as facts.
- Inherent and residual risk are different.
- Control effectiveness should be assessed before claiming that risk has been reduced.

I am still developing my understanding of these concepts.

The purpose of the exercise was to practise, identify gaps in my reasoning and improve.

---

## 6. Screenshots

Screenshots of BankGuard's dashboard, guided simulations and risk-assessment workspace can be added here as the project develops.

The interface includes a locally hosted dashboard and structured project workspaces for recording risks, evidence, assessments, findings and remediation actions.

All example banking information is fictional.

---

## 7. Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Backend application logic |
| SQLite | Local database |
| JDBC | Database connectivity |
| Maven | Build and dependency management |
| HTML | User interface structure |
| CSS | Styling and layout |
| JavaScript | Browser interactions |
| JUnit | Automated testing |
| Git | Version control |
| GitHub | Source code hosting |

BankGuard uses a layered architecture with separate web, service, repository and database components.

It also retains the original Java console application.

---

## 8. Getting Started

BankGuard runs locally on your computer.

You don't need to deploy a cloud server.

### Requirements

Install:

- Java Development Kit (JDK) 17.
- Apache Maven.
- Git, if cloning the repository.
- A modern web browser.

VS Code is recommended for exploring the source code, although it is not required to run the compiled application.

### Step 1 — Download BankGuard

The latest development features are currently available on the following branch:

`feature/bankguard-complete-platform`

**Option A: Download the ZIP**

1. Open the development branch on GitHub.
2. Click **Code**.
3. Select **Download ZIP**.
4. Extract the ZIP.
5. Open the extracted project folder.

**Option B: Clone the development branch**

```bash
git clone --branch feature/bankguard-complete-platform --single-branch https://github.com/siyabongamsengana/bankguard.git
cd bankguard
```

### Step 2 — Start BankGuard

Open a terminal inside the folder containing `pom.xml`.

On Windows PowerShell, you can use the launcher:

```powershell
.\Start-BankGuard.ps1
```

The launcher builds the application on first use and starts the compiled application on subsequent launches.

If PowerShell restricts script execution, or you prefer to run the application manually, use the commands below instead. There is no need to change your execution policy.

First, compile BankGuard and copy its runtime dependencies:

```powershell
mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies "-DincludeScope=runtime"
```

Then start the application:

```powershell
java -cp "target/classes;target/dependency/*" com.bankguard.web.WebApp
```

On macOS or Linux, replace the classpath semicolon with a colon.

### Step 3 — Open BankGuard

Once the server starts, open:

**http://127.0.0.1:8080**

Keep the terminal running while using BankGuard.

### Step 4 — Create an Account

On a fresh database, complete the initial administrator setup.

Use **People & access** to create additional accounts for the roles you want to simulate.

For a basic learning exercise, start with a GRC Analyst account and a personal learning project.

### Step 5 — Start Learning

1. Open the **Learning** dashboard.
2. Create or select a project.
3. Choose a guided simulation.
4. Read the fictional assignment.
5. Create the required GRC records.
6. Submit your reasoning.
7. Review the learning feedback.
8. Continue through the scenario.

Your work is stored in the local SQLite database.

### Important: Existing Users

If you already have a BankGuard installation, back up your SQLite database before upgrading.

Test database upgrades using a separate copy.

Do not overwrite your only copy of an existing BankGuard database.

For detailed setup, recovery instructions and known limitations, see:

[Windows Setup and Release Acceptance Guide](docs/release-acceptance.md)

---

## 9. Running Automated Tests

From the project folder, run:

```bash
mvn clean test
```

The development build at commit `802844cdef87a2d90c95b0794141e14b79e6fe43` reported:

- 140 passing Maven tests.
- Successful GitHub Actions checks.
- Chromium acceptance testing covering six simulation categories.
- Database migration and integrity tests.
- Multi-account access-control tests.
- Reporting and persistence checks.

These results describe that specific tested development build.

They do not guarantee that every installation, browser or user environment will behave identically.

---

## 10. Project Documentation and Reporting

BankGuard supports saving and organising fictional GRC assessment records.

The development build includes:

- Structured project registers.
- Linked assessment records.
- Revision history.
- Project dashboards.
- CSV register exports.
- Branded PDF reports.
- Historical report snapshots.
- Private portfolio entries.

These features allow learners to review their decisions and document what they practised.

Portfolio outputs should always be identified as simulated work rather than professional banking engagements.

---

## 11. Current Development Status

BankGuard is an active learning and software development project.

The development branch includes working implementations of risk management, evidence attachments, findings, remediation, independent reviews, guided simulations, third-party assessments, AI governance documentation and Business Analysis traceability.

However, the platform is not finished.

### Areas Still Being Improved

- More detailed and longer learning scenarios.
- Formal approval processes for vendor and AI lifecycle changes.
- More advanced CRO reporting.
- Specialised reporting and CSV exports.
- Additional usability improvements.
- Broader browser and accessibility testing.
- Windows installation verification across different environments.
- Further application security assessment.

The application has not undergone a production security certification or formal assurance assessment.

**BankGuard is not a certified GRC product, PCI DSS assessment tool or production banking system.**

It is intended for education, experimentation and simulated learning.

Do not upload real banking secrets, customer information, payment card numbers or confidential organisational evidence.

---

## 12. My Learning Journey

BankGuard is more than a software project for me.

It's also a way to learn about the relationship between business processes, technology, security, risk and governance.

Through developing and using the platform, I've been exploring:

- Java programming.
- Relational databases.
- Business requirements.
- Systems analysis.
- Authentication and access control.
- Risk assessment.
- Security control testing.
- Evidence management.
- Governance and accountability.
- Software testing.
- Documentation.

I've also used AI-assisted development and learning tools as part of the process, while working to understand the decisions, workflows and functionality behind the application.

There are many areas where my understanding is still developing.

I don't see BankGuard as proof that I know everything about GRC. I see it as a way to practise, make mistakes, ask questions and improve over time.

My hope is that it may also be useful to other students and beginners who want a practical environment in which to explore GRC.

---

## 13. Feedback and Contributions

If you're studying GRC, IT risk, cybersecurity or Business Analysis, you're welcome to explore BankGuard.

You can download the project, run it locally and work through the fictional scenarios.

If you encounter a bug, identify something that could be improved or have suggestions based on your experience, I'd appreciate your feedback.

You can share suggestions or bug reports using GitHub Issues.

Feedback from GRC professionals, students, software developers and others interested in the field is welcome.

I'm particularly interested in learning how to make the simulated workflows more realistic and useful.

---

## 14. Disclaimer

BankGuard is an independent educational project.

Ubuntu Digital Bank and its associated scenarios, employees, evidence and assessment results are fictional.

The application does not provide formal compliance certification, professional audit assurance or regulatory approval.

Any references to PCI DSS, ISO standards or other GRC frameworks are for educational purposes.

The platform is not affiliated with or endorsed by any banking institution, standards organisation or regulatory authority.

---

### Final Note

I started BankGuard because I wanted to find a better way to practise what I was learning.

It is still a work in progress, but I hope it can become a useful learning environment for others interested in GRC.

**Learning, applying, making mistakes and improving — one project at a time.**
