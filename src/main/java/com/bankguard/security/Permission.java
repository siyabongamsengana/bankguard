
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURITY PERMISSIONS
// ============================================================

// I define the actions employees may perform.

public enum Permission {

    VIEW_GRC_RECORDS,
    VIEW_GRC_AUDIT,

    REGISTER_RISK,
    RECORD_ASSESSMENT,
    REGISTER_EVIDENCE,

    MANAGE_REMEDIATION,

    REVIEW_ASSESSMENT,
    VERIFY_REMEDIATION,

    CLOSE_FINDING,
    APPROVE_RISK_DECISION,

    MANAGE_ACCOUNTS
}
