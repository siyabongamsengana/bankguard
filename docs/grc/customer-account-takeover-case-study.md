# GRC CASE STUDY
## Customer Account Takeover Risk Assessment

**Project:** BankGuard  
**Organisation:** Ubuntu Digital Bank (Fictional)  
**Risk Reference:** R-001  
**Discipline:** Governance, Risk and Compliance (GRC)  
**Assessment:** IT Risk Assessment and Security Control Testing  
**Project Type:** AI-Assisted Learning Project

---

## 1. Executive Summary

This case study documents a simulated customer account takeover risk assessment conducted as part of my BankGuard learning project.

The purpose was to understand how a GRC analyst identifies technology risks, evaluates security controls, assesses evidence, documents findings and recommends corrective actions.

The assessment focused on four security controls: Multi-Factor Authentication, phishing awareness training, suspicious-login monitoring and customer account recovery verification.

Two important weaknesses were explored:

- Suspicious-login monitoring initially failed to detect two of twenty simulated scenarios.
- Account recovery testing identified a weakness that could allow password resets using publicly available information.

The exercise resulted in recommendations to strengthen security controls, document remediation, perform independent verification and maintain accountability.

**Key learning outcome:** Improvements to individual controls do not automatically mean that the overall risk has been sufficiently reduced.

---

## 2. Business Context

Ubuntu Digital Bank is a fictional South African digital bank used to simulate realistic banking risk management activities.

Digital banks rely on technology to provide customers with access to their accounts and financial services.

One relevant technology risk is **Customer Account Takeover**, where an unauthorised person gains access to a customer's account.

### Potential Business Impact

- Unauthorised financial transactions.
- Financial losses.
- Exposure of confidential customer information.
- Reputational damage.
- Customer complaints and loss of trust.
- Operational and regulatory consequences.

The bank therefore needs appropriate security controls to prevent, detect and respond to account takeover attempts.

---

## 3. Risk Identification and Assessment

### 3.1 Risk Statement

There is a risk that unauthorised individuals could gain access to customer banking accounts through phishing, stolen credentials or weaknesses in account recovery processes.

### 3.2 Initial Risk Assessment

| Assessment Factor | Rating |
|---|---|
| Likelihood | 3/5 |
| Impact | 5/5 |
| Risk Score | 15/25 |
| Risk Treatment | Reduce |

**Risk calculation:**

Risk Score = Likelihood × Impact

3 × 5 = 15

### 3.3 Risk Rating Justification

**Likelihood — 3/5**

I selected a likelihood rating of 3 because the fictional bank had security controls in place, but weaknesses remained that could increase the possibility of unauthorised account access.

**Impact — 5/5**

I selected an impact rating of 5 because account takeover could have serious financial, operational and reputational consequences.

### 3.4 Risk Treatment Decision

**Decision: Reduce the risk.**

I recommended further risk reduction instead of accepting the existing risk because the possible consequences were significant and some controls required improvement.

These ratings represent simulated professional judgement rather than a validated assessment of a real bank.

---

## 4. Existing Security Controls

The following security controls were considered during the assessment.

| Control | Initial Condition | Purpose |
|---|---|---|
| Multi-Factor Authentication | Enforced for relevant access | Reduce unauthorised access |
| Phishing Awareness Training | Partially implemented | Reduce phishing-related compromise |
| Suspicious-Login Monitoring | Tested | Detect unusual login behaviour |
| Account Recovery Verification | Initially not tested | Verify identity during password resets |

### Assessment Observation

The existence of a security control does not automatically prove that it is effective.

Controls need appropriate testing, sufficient evidence and documented conclusions.

---

## 5. Control Assessment: Suspicious-Login Monitoring

### 5.1 Control Objective

To identify suspicious login attempts and support timely investigation.

### 5.2 Testing Procedure

Twenty fictional suspicious-login scenarios were used to evaluate the monitoring control.

### 5.3 Initial Test Results

| Testing Indicator | Result |
|---|---:|
| Total scenarios | 20 |
| Alerts generated | 18 |
| Alerts missed | 2 |
| Alerts investigated within target | 18 |

### 5.4 Assessment Finding

Two suspicious-login attempts were not detected by the monitoring system.

Although all generated alerts were investigated within the target response time, the missed alerts indicated a weakness in the detection control.

### 5.5 Root-Cause Analysis

The simulated investigation identified that new devices were not being flagged correctly by the detection rules.

### 5.6 Recommended Corrective Action

I recommended that the weakness be escalated to the responsible risk owner, the detection rules be updated and the control be retested.

### 5.7 Retesting Results

Following the simulated improvements:

| Testing Indicator | Result |
|---|---:|
| Total scenarios | 20 |
| Alerts generated | 20 |
| Alerts missed | 0 |
| Alerts investigated within target | 20 |

### 5.8 Assessment Conclusion

The control demonstrated improved performance during the second simulated testing round.

However, successfully detecting all twenty scenarios does not prove that every possible account takeover attempt would be detected.

---

## 6. Control Assessment: Account Recovery Verification

### 6.1 Control Objective

To ensure that customers are properly identified before their account credentials can be reset.

### 6.2 Testing Procedure

Four fictional account recovery scenarios were assessed to determine whether appropriate identity verification procedures were followed.

### 6.3 Testing Results

| Testing Indicator | Result |
|---|---:|
| Total scenarios | 4 |
| Passed | 3 |
| Failed | 1 |

### 6.4 Identified Weakness

In the failed scenario, an employee approved a password reset using answers to security questions that could be obtained from publicly available information.

### 6.5 Formal Finding

**Finding Title:** Weak Customer Identity Verification During Account Recovery

**Severity:** High

**Description:** The account recovery process could allow password resets without sufficiently reliable customer identity verification.

**Risk Implication:** An unauthorised individual could potentially exploit the weakness to gain access to a customer's banking account.

### 6.6 Recommended Corrective Actions

1. Strengthen customer identity verification procedures.
2. Review and update account recovery requirements.
3. Train relevant employees on the revised procedures.
4. Conduct additional account recovery testing.
5. Obtain independent verification of the completed corrective work.

---

## 7. Remediation and Governance

Identifying a weakness is only one part of risk management.

The organisation also needs a structured process to ensure that weaknesses are corrected appropriately.

### 7.1 Remediation Assignment

Corrective actions should be assigned to accountable employees with documented responsibilities and deadlines.

### 7.2 Completion Evidence

Employees should provide suitable evidence supporting the completion of corrective actions.

### 7.3 Independent Verification

A different registered employee should evaluate whether corrective work has been completed satisfactorily.

Possible decisions include:

- **Verified:** The documented remediation satisfies the verification requirements.
- **Rejected:** The evidence or corrective work does not satisfy the verification requirements.

### 7.4 Formal Finding Closure

A finding should only be closed when the required remediation and verification conditions have been met.

BankGuard includes automated business rules supporting this process.

However, the current prototype does not authenticate users, so these rules are not equivalent to production-grade access controls.

---

## 8. Residual Risk Assessment

After considering the simulated improvements, the residual risk rating remained unchanged.

| Assessment Factor | Rating |
|---|---|
| Residual Likelihood | 3/5 |
| Residual Impact | 5/5 |
| Residual Risk Score | 15/25 |

### Justification

Although suspicious-login monitoring improved, phishing awareness training remained partially implemented and the account recovery weakness had not yet been fully resolved during the original risk assessment.

I therefore did not consider it appropriate to lower the overall risk rating solely because one security control performed better during retesting.

---

## 9. Key Lessons Learned

### Risk Assessments Require Justification

A risk rating should be supported by clear reasoning rather than selected without explanation.

### Controls Must Be Tested

The existence of a control does not automatically demonstrate that the control is operating effectively.

### Evidence Supports Decisions

Findings, remediation completion and verification decisions should have appropriate supporting evidence.

### Failed Tests Create Learning Opportunities

Control failures can reveal weaknesses that would otherwise remain unidentified.

### Accountability Matters

Risk owners, remediation employees and reviewers need clearly defined responsibilities.

### Independent Verification Strengthens Governance

Corrective work should not automatically be treated as effective simply because it has been marked as completed.

---

## 10. Recommendations for Further Improvement

To strengthen the assessment, I would like to improve:

- Control-testing methodology.
- Sample selection and justification.
- Evidence sufficiency and reliability.
- Risk severity classification.
- Residual risk reassessment.
- Management escalation procedures.
- Documentation of independent reviews.

---

## 11. Professional Development Reflection

This exercise has helped me develop a better understanding of how technology risk management operates within a simulated banking environment.

It has also shown me the importance of questioning assumptions, evaluating evidence and supporting decisions with clear reasoning.

I would welcome feedback from experienced GRC professionals on how these assessments could better reflect industry practice.

---

## 12. Project Disclosure

This case study forms part of BankGuard, my AI-assisted GRC and Business Analysis learning project.

All banking scenarios, employees, testing outcomes and evidence references are fictional.

I have participated in defining the project, working through GRC decisions, evaluating simulated evidence, guiding development and testing functionality. The software implementation and preparation of this document have involved substantial AI assistance.

This case study demonstrates my learning and developing understanding rather than professional employment experience within a real bank.
:::