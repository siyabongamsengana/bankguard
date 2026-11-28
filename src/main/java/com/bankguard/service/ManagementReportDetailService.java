
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT DETAIL SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my repository to retrieve detailed GRC reports.

import com.bankguard.repository.ManagementReportDetailRepository;

import com.bankguard.repository.ManagementReportDetailRepository.HighPriorityFinding;
import com.bankguard.repository.ManagementReportDetailRepository.OverdueAction;
import com.bankguard.repository.ManagementReportDetailRepository.ControlEffectiveness;

import java.sql.SQLException;
import java.util.List;

// ============================================================
// MANAGEMENT REPORT DETAIL SERVICE
// ============================================================

public class ManagementReportDetailService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final ManagementReportDetailRepository reportRepository;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public ManagementReportDetailService() {

        // I prepare my repository to retrieve
        // the management reporting information.

        reportRepository =
                new ManagementReportDetailRepository();
    }

    // ========================================================
    // 3. DEFINING MY DETAILED MANAGEMENT REPORT
    // ========================================================

    // I combine three reporting lists into one object
    // that the future web dashboard can use.

    public record DetailedManagementReport(

            List<HighPriorityFinding> highPriorityFindings,

            List<OverdueAction> overdueActions,

            List<ControlEffectiveness> controlEffectiveness

    ) {

        // I protect the report from null lists
        // and accidental changes after creation.

        public DetailedManagementReport {

            highPriorityFindings =
                    List.copyOf(highPriorityFindings);

            overdueActions =
                    List.copyOf(overdueActions);

            controlEffectiveness =
                    List.copyOf(controlEffectiveness);
        }
    }

    // ========================================================
    // 4. GENERATING MY DETAILED MANAGEMENT REPORT
    // ========================================================

    public DetailedManagementReport generateDetailedReport()
            throws SQLException {

        // ========== DECLARATIONS ==========

        List<HighPriorityFinding> findings;

        List<OverdueAction> actions;

        List<ControlEffectiveness> controls;

        DetailedManagementReport report;

        // ========== PROCESSING ==========

        // I retrieve unresolved High and Critical findings.
        findings =
                reportRepository.getHighPriorityFindings();

        // I retrieve incomplete actions that are overdue.
        actions =
                reportRepository.getOverdueActions();

        // I retrieve the latest assessment conclusion
        // for each registered control.
        controls =
                reportRepository.getControlEffectiveness();

        // I combine all three reports into one result.
        report = new DetailedManagementReport(
                findings,
                actions,
                controls
        );

        // ========== OUTPUT ==========

        return report;
    }

    // ========================================================
    // 5. RETRIEVING HIGH-PRIORITY FINDINGS
    // ========================================================

    public List<HighPriorityFinding> getHighPriorityFindings()
            throws SQLException {

        // I allow management to request only
        // serious unresolved findings.

        return List.copyOf(
                reportRepository.getHighPriorityFindings()
        );
    }

    // ========================================================
    // 6. RETRIEVING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public List<OverdueAction> getOverdueActions()
            throws SQLException {

        // I allow management to request only
        // corrective actions that are overdue.

        return List.copyOf(
                reportRepository.getOverdueActions()
        );
    }

    // ========================================================
    // 7. RETRIEVING CONTROL EFFECTIVENESS
    // ========================================================

    public List<ControlEffectiveness> getControlEffectiveness()
            throws SQLException {

        // I allow management to view the latest
        // recorded assessment of each control.

        return List.copyOf(
                reportRepository.getControlEffectiveness()
        );
    }
}
