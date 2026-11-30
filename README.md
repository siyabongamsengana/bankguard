BankGuard

Banking GRC & Business Analysis Learning Platform

Backend milestone: v1.4 — Authentication, access control and GRC workflows
Web milestone: v1.5 — Local browser interface in development
Industry focus: Banking and Financial Services
Technology: Java 17 · SQLite · JDBC · Maven · JUnit · HTML/CSS/JavaScript
Deployment: Local computer only; not publicly hosted

Project status — 30 November 2026: BankGuard v1.4 was merged into the main GitHub branch following successful automated tests. The v1.5 web application is under development. Browser-based account creation, a dedicated CRO dashboard and complete browser testing are not yet finished.

1. About BankGuard

BankGuard is my AI-assisted Governance, Risk and Compliance (GRC) and Business Analysis learning platform.

I started building BankGuard to gain practical experience in how banks manage technology risks, evaluate security controls, document evidence, address weaknesses and make accountable decisions.

The platform uses Ubuntu Digital Bank, a fictional South African digital bank, to simulate realistic GRC responsibilities.

My involvement includes identifying business problems, defining system requirements, designing workflows, documenting risk decisions, working with AI-assisted Java development, testing functionality and improving the system.

BankGuard is an educational project, not production banking software.

2. The Business Problem

Within banking environments, technology risks, security controls, findings and remediation activities may be managed across different spreadsheets and documents.

This can create several challenges:

Fragmented risk information.

Missing or inconsistent evidence references.

Unclear accountability.

Poor remediation tracking.

Limited management visibility.

Incomplete decision histories.

BankGuard's proposed solution is a centralised GRC application that connects risks, controls, testing, evidence, findings, remediation and management reporting.

3. System Architecture

BankGuard follows a layered architecture.

      LOCAL WEB APPLICATION
          (Version 1.5)
                |
                v
       JAVA WEB INTERFACE
                |
                v
      AUTHENTICATION & RBAC
                |
                v
         SERVICE LAYER
    Validation & Business Rules
                |
                v
       REPOSITORY LAYER
          JDBC / SQL
                |
                v
        SQLITE DATABASE

The original Java console application also uses the backend services.

The web application does not replace the existing backend. It provides a more accessible interface for the same GRC functions.

Backend Components

Component

Responsibility

Database Manager

SQLite database setup and migrations

Risk Services

Risk registration, scoring and management

Control Services

Security control registration and assessment

Evidence Services

Evidence descriptions and references

Finding Services

Weakness identification and ownership

Remediation Services

Corrective actions and deadlines

Review Services

Independent assessment and remediation verification

Closure Services

Formal finding closure

Project Services

GRC projects and tasks

Reporting Services

Management summaries and detailed reports

Authentication Services

Login, password verification and account security

Authorisation Services

Role-based access control

Security Audit Services

Security events and accountability records

4. Risk Management

BankGuard includes an IT risk register.

Users with the appropriate permissions can:

Register technology risks.

Describe risk scenarios.

Assess likelihood and impact.

Assign risk owners.

Track risk status.

Maintain selected audit records.

Risk Scoring

Risk Score = Likelihood × Impact

Likelihood and impact are rated from 1 to 5.

The resulting risk score ranges from 1 to 25.

5. GRC Project Workspace

BankGuard includes an existing backend for managing GRC projects and tasks.

Users can organise practical learning activities involving:

IT Risk Assessments.

PCI DSS Gap Analysis.

Security Control Testing.

Third-Party Risk Management.

IT Security Compliance.

AI Governance.

Existing backend functionality supports creating projects, recording tasks, updating task statuses and monitoring progress.

The web application will make these functions accessible through a personal workspace.

Additional project-specific assignments and learning modules are planned.

6. Security Control Management

BankGuard allows security controls to be linked to identified risks.

The system supports:

Control registration.

Control objectives.

Control ownership.

Control frequency.

Preventive, Detective and Corrective classifications.

Control assessments.

Control Testing

Assessments document the testing procedure, assessment period, observations and conclusions.

Supported conclusions include:

Not Tested.

Effective.

Ineffective.

Inconclusive.

Evidence is currently stored as descriptions and references rather than securely uploaded files.

7. Findings and Remediation

BankGuard includes a structured workflow for addressing weaknesses.

Findings

Users can register findings linked to control assessments, classify their severity, assign owners, establish deadlines and monitor their status.

Remediation

The system supports corrective action registration, assigned responsibilities, deadlines and completion evidence references.

Independent Verification

BankGuard separates performing corrective work from independently verifying that work.

The system includes checks designed to prevent employees from approving or verifying their own work.

Formal Closure

Before closing a finding, BankGuard checks that:

Required corrective actions exist.

Corrective actions are completed.

Completion evidence references exist.

Independent verification has succeeded.

Written closure reasons are provided.

These business rules support accountability and segregation of duties.

8. Authentication and Role-Based Access Control

Version 1.4 introduced authentication and security controls.

These include:

Employee accounts.

Password hashing.

Login attempt restrictions.

Account lockout.

Role-based permissions.

Session expiration.

Session revocation.

Administrator account controls.

Security audit records.

User Roles

Role

Main Responsibility

Risk Analyst

Risk assessments, control testing and evidence

IT Operations Manager

Remediation actions and corrective work

Independent Reviewer

Assessment reviews and remediation verification

Internal Auditor

Reviewing GRC information

Chief Risk Officer (CRO)

Governance decisions and management oversight

Administrator

Account and role management

Permissions are enforced through backend services rather than relying only on interface restrictions.

9. Management Reporting

Version 1.3 introduced BankGuard's management reporting backend.

Five reporting indicators are supported:

Indicator

Purpose

Total IT Risks

Monitor registered risks

High-Priority Findings

Identify unresolved High and Critical findings

Overdue Remediation

Monitor incomplete actions past their deadlines

Completed Actions

Track completed corrective work

Awaiting Verification

Identify work requiring independent verification

Detailed reports also contain information about finding severity, ownership, deadlines and control assessment conclusions.

CRO Dashboard

The planned dedicated CRO web dashboard will build on these existing reporting services.

Its purpose is to help senior risk management understand risk exposure, outstanding corrective actions and governance decisions.

This dedicated browser experience is not yet fully implemented or verified.

10. BankGuard Web Application — Version 1.5

BankGuard is being developed into a local web application using its existing Java backend and SQLite database.

Design

The interface follows a minimalistic banking-software design with:

The original BankGuard shield-and-pillars logo.

Deep navy and muted gold branding.

Clean navigation.

Structured tables and dashboards.

Responsive layouts.

Smooth, restrained animations.

Reduced-motion accessibility support.

Web Features Under Development

Account Creation and Login

Create the first administrator through a protected browser setup process, then use authenticated accounts to access the system.

Personal Workspace

Create and manage GRC projects and tasks through the browser.

Role-Specific Dashboards

Provide appropriate workspaces for analysts, reviewers, auditors, administrators and the CRO.

GRC Workflows

Complete risk assessments, control testing, evidence documentation, findings and remediation activities using the browser interface.

Portfolio Showcase

Present selected fictional case studies, learning activities and documented results without exposing private accounts or database records.

Future Learning Modules

Introduce structured practical assignments covering PCI DSS, third-party risk, information security and AI governance.

These features are being developed incrementally; they should not all be treated as completed functionality.

11. Practical GRC Case Study

Customer Account Takeover — Ubuntu Digital Bank

Risk Reference: R-001

Assessment Factor

Simulated Result

Likelihood

3/5

Impact

5/5

Risk Score

15/25

Risk Treatment

Reduce

Initial suspicious-login detection

18/20 scenarios

Detection after improvement

20/20 scenarios

Account recovery testing

3/4 scenarios passed

The exercise explored Multi-Factor Authentication, phishing awareness, suspicious-login monitoring and account recovery verification.

It helped demonstrate the importance of root-cause analysis, evidence-based decisions, residual risk and corrective action accountability.

All scenarios and outcomes are fictional.

Customer Account Takeover — Full Case Study

12. Business Analysis Case Study

BankGuard also serves as a practical Business Analysis learning exercise.

The project explores:

Business problem identification.

Stakeholder analysis.

Requirements gathering.

Functional and non-functional requirements.

Business process analysis.

Business rules.

Data modelling.

System design.

System testing.

Example Requirement

Requirement: BankGuard must prevent formal finding closure unless required remediation and independent verification conditions have been satisfied.

This requirement was translated into Java validation rules, database operations and automated tests.

BankGuard — Business Analysis Case Study

13. Technology Stack

Technology

Purpose

Java 17

Backend application logic

SQLite

Local data storage

JDBC

Database connectivity

SQL

Queries and database relationships

Maven

Project builds and dependencies

JUnit

Automated testing

HTML

Web interface structure

CSS

Styling and responsive layouts

JavaScript

Browser interactions and animations

Git

Version control

GitHub

Source code and portfolio

VS Code

Development environment

14. Installation and Testing

Requirements

Java 17 or newer.

Apache Maven.

VS Code or another Java development environment.

Clone BankGuard

git clone https://github.com/siyabongamsengana/bankguard.git

Open the Project

cd bankguard

Run Automated Tests

mvn clean test

Start the Console Application

Run the com.bankguard.App main class.

Start the Web Application

In the separate v1.5 development build, run com.bankguard.web.WebApp.

Open:

http://127.0.0.1:8080

The web application runs on the local computer and is not publicly hosted.

Testing Status

Version 1.4: Local Maven tests and GitHub checks were reported passing before the integration was merged.

Version 1.5: The web application is still undergoing development and verification. Complete browser onboarding, multi-role testing and end-to-end acceptance testing remain outstanding.

Passing automated tests does not establish production security readiness.

15. Development Roadmap

Version

Milestone

Status

v1.0

Core risk register and GRC projects

Implemented

v1.1

Controls, assessments and evidence

Implemented

v1.2

Findings, remediation and verification

Implemented

v1.3

Management reporting backend

Implemented

v1.4

Authentication, RBAC and session management

Merged; tests reported passing

v1.5

Local browser interface and branding

In development

Future

Browser account setup and personal workspaces

Planned / in progress

Future

Dedicated CRO dashboard

Planned

Future

PCI DSS, third-party risk and AI governance learning modules

Planned

16. Security and Limitations

BankGuard is an educational prototype designed for fictional banking scenarios.

Current limitations include:

Evidence references rather than secure evidence-file storage.

Incomplete browser onboarding and acceptance testing.

No independent validation of fictional control results.

No production security certification.

No formal approval for use within a real financial institution.

The application should not be exposed to a public network or the internet without substantial security improvements and independent review.

BankGuard does not claim to provide certified PCI DSS, ISO 27001 or AI-governance assessments.

17. My Involvement and AI Assistance

BankGuard is an AI-assisted development project.

My responsibilities include defining the project's vision, identifying business problems, developing requirements, shaping GRC workflows, documenting decisions, testing functionality and evaluating improvements.

AI assistance has contributed substantially to the Java and web implementation.

The purpose of BankGuard is to strengthen my practical understanding of GRC, Business Analysis and how information systems support risk management.

I welcome constructive feedback and guidance from professionals in banking GRC, IT risk, information security and Business Analysis.

Disclaimer

Ubuntu Digital Bank and all associated employees, risk scenarios, control-testing outcomes and evidence references are fictional.

BankGuard is not affiliated with any real financial institution or regulatory body.

It is an independent educational and portfolio project intended to support practical learning and professional development.
