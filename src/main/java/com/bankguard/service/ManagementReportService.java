
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I retrieve reporting information from my repository
// and combine the results into one management report.

import com.bankguard.model.ManagementReport;
import com.bankguard.repository.ManagementReportRepository;

import java.sql.SQLException;

public class ManagementReportService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final ManagementReportRepository reportRepository;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public ManagementReportService() {

        // I prepare my repository to access
        // the banking GRC reporting information.

        reportRepository = new ManagementReportRepository();
    }

    // ========================================================
    // 3. GENERATING A MANAGEMENT REPORT
    // ========================================================

    public ManagementReport generateReport()
            throws SQLException {

        // ========== DECLARATIONS ==========

        int totalRisks;
        int highRiskFindings;
        int overdueActions;
        int completedActions;
        int awaitingVerification;

        ManagementReport report;

        // ========== PROCESSING ==========

        // I retrieve the total number of IT risks.
        totalRisks = reportRepository.getTotalRisks();

        // I identify unresolved High and Critical findings.
        highRiskFindings =
                reportRepository.getHighRiskFindings();

        // I count corrective actions past their deadlines.
        overdueActions =
                reportRepository.getOverdueActions();

        // I count corrective actions marked as completed.
        completedActions =
                reportRepository.getCompletedActions();

        // I identify findings awaiting successful
        // independent remediation verification.
        awaitingVerification =
                reportRepository.getAwaitingVerification();

        // I combine these figures into one report.
        report = new ManagementReport(
                totalRisks,
                highRiskFindings,
                overdueActions,
                completedActions,
                awaitingVerification
        );

        // ========== OUTPUT ==========

        return report;
    }
}
