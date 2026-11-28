
package com.bankguard.model;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT MODEL
// ============================================================

// I use this record to store the five indicators
// that management needs to monitor banking GRC risks.

public record ManagementReport(

        int totalRisks,

        int highRiskFindings,

        int overdueActions,

        int completedActions,

        int awaitingVerification

) {

    // ========================================================
    // VALIDATING MY MANAGEMENT REPORT
    // ========================================================

    public ManagementReport {

        // I prevent negative reporting totals.

        if (totalRisks < 0
                || highRiskFindings < 0
                || overdueActions < 0
                || completedActions < 0
                || awaitingVerification < 0) {

            throw new IllegalArgumentException(
                    "Management report totals cannot be negative."
            );
        }
    }
}
