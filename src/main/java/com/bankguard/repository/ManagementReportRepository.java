
package com.bankguard.repository;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT REPOSITORY
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my database connection to retrieve GRC statistics.

import com.bankguard.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ManagementReportRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I store the SQL queries used in my management report.

    private static final String TOTAL_RISKS_SQL =
            "SELECT COUNT(*) FROM risks";

    private static final String HIGH_FINDINGS_SQL =
            "SELECT COUNT(*) FROM grc_findings " +
            "WHERE severity IN ('High', 'Critical') " +
            "AND status <> 'Closed'";

    private static final String OVERDUE_ACTIONS_SQL =
            "SELECT COUNT(*) FROM grc_remediation_actions " +
            "WHERE status <> 'Completed' " +
            "AND date(due_date) < date('now')";

    private static final String COMPLETED_ACTIONS_SQL =
            "SELECT COUNT(*) FROM grc_remediation_actions " +
            "WHERE status = 'Completed'";

    private static final String AWAITING_VERIFICATION_SQL =
            "SELECT COUNT(*) FROM grc_findings f " +
            "WHERE f.status <> 'Closed' " +
            "AND EXISTS (" +
            " SELECT 1 FROM grc_remediation_actions a " +
            " WHERE a.finding_id = f.finding_id" +
            ") " +
            "AND NOT EXISTS (" +
            " SELECT 1 FROM grc_remediation_actions a " +
            " WHERE a.finding_id = f.finding_id " +
            " AND a.status <> 'Completed'" +
            ") " +
            "AND NOT EXISTS (" +
            " SELECT 1 FROM grc_remediation_verifications v " +
            " WHERE v.finding_id = f.finding_id " +
            " AND v.decision = 'Verified'" +
            ")";

    // ========================================================
    // 2. COUNTING DATABASE RECORDS
    // ========================================================

    private int getCount(String sql) throws SQLException {

        // ========== DECLARATIONS ==========

        int total;

        // ========== INITIALISATION ==========

        total = 0;

        // ========== PROCESSING ==========

        // I connect to the database and execute
        // the selected management reporting query.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql);
             ResultSet results = stmt.executeQuery()) {

            if (results.next()) {

                total = results.getInt(1);
            }
        }

        // ========== OUTPUT ==========

        return total;
    }

    // ========================================================
    // 3. COUNTING REGISTERED IT RISKS
    // ========================================================

    public int getTotalRisks() throws SQLException {

        // I count all risks in the risk register.

        return getCount(TOTAL_RISKS_SQL);
    }

    // ========================================================
    // 4. COUNTING HIGH-SEVERITY OPEN FINDINGS
    // ========================================================

    public int getHighRiskFindings() throws SQLException {

        // I count High and Critical findings
        // that have not been formally closed.

        return getCount(HIGH_FINDINGS_SQL);
    }

    // ========================================================
    // 5. COUNTING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public int getOverdueActions() throws SQLException {

        // I count incomplete actions whose
        // due dates have already passed.

        return getCount(OVERDUE_ACTIONS_SQL);
    }

    // ========================================================
    // 6. COUNTING COMPLETED REMEDIATION ACTIONS
    // ========================================================

    public int getCompletedActions() throws SQLException {

        // I count actions marked as Completed.

        return getCount(COMPLETED_ACTIONS_SQL);
    }

    // ========================================================
    // 7. COUNTING FINDINGS AWAITING VERIFICATION
    // ========================================================

    public int getAwaitingVerification() throws SQLException {

        // I count findings where every corrective action
        // is completed but successful independent
        // verification has not been recorded.

        return getCount(AWAITING_VERIFICATION_SQL);
    }
}
