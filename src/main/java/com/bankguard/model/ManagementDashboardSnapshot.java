
package com.bankguard.model;

// ============================================================
// BANKGUARD v1.3 - CRO MANAGEMENT DASHBOARD SNAPSHOT
// ============================================================

// I keep one dated, read-only report for management.

import com.bankguard.repository.ManagementReportDetailRepository.HighPriorityFinding;
import com.bankguard.repository.ManagementReportDetailRepository.OverdueAction;
import com.bankguard.repository.ManagementReportDetailRepository.ControlEffectiveness;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record ManagementDashboardSnapshot(

        LocalDate asOfDate,

        ManagementReport summary,

        List<HighPriorityFinding> highPriorityFindings,

        List<OverdueAction> overdueActions,

        List<ControlEffectiveness> controlEffectiveness

) {

    // ========================================================
    // 1. VALIDATING AND PROTECTING REPORT DATA
    // ========================================================

    public ManagementDashboardSnapshot {

        // I require a date for every management report.

        Objects.requireNonNull(
                asOfDate,
                "Report date is required."
        );

        // I require the five management indicators.

        Objects.requireNonNull(
                summary,
                "Report summary is required."
        );

        // I make defensive copies so that another class
        // cannot change the lists after report generation.

        highPriorityFindings =
                List.copyOf(highPriorityFindings);

        overdueActions =
                List.copyOf(overdueActions);

        controlEffectiveness =
                List.copyOf(controlEffectiveness);
    }
}
