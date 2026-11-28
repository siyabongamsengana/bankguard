
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT DASHBOARD SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use one read transaction to generate consistent
// management totals and their supporting detail lists.

import com.bankguard.database.DatabaseManager;

import com.bankguard.model.ManagementDashboardSnapshot;
import com.bankguard.model.ManagementReport;

import com.bankguard.repository.ManagementReportDetailRepository.HighPriorityFinding;
import com.bankguard.repository.ManagementReportDetailRepository.OverdueAction;
import com.bankguard.repository.ManagementReportDetailRepository.ControlEffectiveness;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.LocalDate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ManagementDashboardService {

    // ========================================================
    // 1. SQL DECLARATIONS
    // ========================================================

    // I count serious findings that have not been closed.

    private static final String HIGH_FINDINGS_FILTER =
            "severity IN ('High','Critical') " +
            "AND status <> 'Closed'";

    // I count an action as overdue only when it is
    // incomplete and due before the report date.

    private static final String OVERDUE_ACTIONS_FILTER =
            "status <> 'Completed' AND due_date < ?";

    // I count a finding as awaiting verification
    // when it has actions, all actions are completed,
    // and no successful verification is recorded.

    private static final String AWAITING_VERIFICATION_SQL =
            "SELECT COUNT(*) FROM grc_findings f " +
            "WHERE f.status <> 'Closed' " +
            "AND EXISTS (" +
            "SELECT 1 FROM grc_remediation_actions a " +
            "WHERE a.finding_id = f.finding_id" +
            ") " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM grc_remediation_actions a " +
            "WHERE a.finding_id = f.finding_id " +
            "AND a.status <> 'Completed'" +
            ") " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM grc_remediation_verifications v " +
            "WHERE v.finding_id = f.finding_id " +
            "AND v.decision = 'Verified'" +
            ")";

    // I retrieve unresolved High and Critical findings
    // together with their owners.

    private static final String FINDINGS_SQL =
            "SELECT f.finding_id, " +
            "f.finding_title, " +
            "f.severity, " +
            "f.status, " +
            "f.due_date, " +
            "u.name AS owner_name " +
            "FROM grc_findings f " +
            "JOIN users u ON u.user_id = f.owner_id " +
            "WHERE f.severity IN ('High','Critical') " +
            "AND f.status <> 'Closed' " +
            "ORDER BY " +
            "CASE f.severity " +
            "WHEN 'Critical' THEN 0 " +
            "ELSE 1 END, " +
            "f.due_date ASC, " +
            "f.finding_id ASC";

    // I retrieve incomplete actions whose deadlines
    // are earlier than the selected report date.

    private static final String ACTIONS_SQL =
            "SELECT a.action_id, " +
            "a.finding_id, " +
            "a.action_description, " +
            "a.status, " +
            "a.due_date, " +
            "u.name AS assigned_employee " +
            "FROM grc_remediation_actions a " +
            "JOIN users u ON u.user_id = a.assigned_to " +
            "WHERE a.status <> 'Completed' " +
            "AND a.due_date < ? " +
            "ORDER BY a.due_date ASC, a.action_id ASC";

    // I retrieve the latest recorded assessment
    // for every registered control.
    //
    // I use the highest test ID as the latest test.
    // This does not prove that the assessment was approved.

    private static final String CONTROLS_SQL =
            "SELECT c.control_id, " +
            "c.control_name, " +
            "c.status AS control_status, " +
            "t.test_id, " +
            "COALESCE(t.conclusion, 'Not Tested') " +
            "AS conclusion " +
            "FROM grc_controls c " +
            "LEFT JOIN grc_control_tests t " +
            "ON t.test_id = (" +
            "SELECT MAX(t2.test_id) " +
            "FROM grc_control_tests t2 " +
            "WHERE t2.control_id = c.control_id" +
            ") " +
            "ORDER BY c.control_id ASC";

    // ========================================================
    // 2. GENERATING TODAY'S MANAGEMENT REPORT
    // ========================================================

    public ManagementDashboardSnapshot generateDashboard()
            throws SQLException {

        // I use today's date when no date is supplied.

        return generateDashboard(LocalDate.now());
    }

    // ========================================================
    // 3. GENERATING ONE DATED DATABASE SNAPSHOT
    // ========================================================

    public ManagementDashboardSnapshot generateDashboard(
            LocalDate asOfDate) throws SQLException {

        // ========== VALIDATION ==========

        // I require an actual reporting date.

        Objects.requireNonNull(
                asOfDate,
                "Report date is required."
        );

        // ========== PROCESSING ==========

        // I connect to BankGuard's SQLite database.

        try (Connection conn = DatabaseManager.connect()) {

            // I use one read transaction for all
            // management reporting queries.
            //
            // SQLite establishes the read snapshot
            // when the first database read begins.

            conn.setAutoCommit(false);

            try {

                // ========== MANAGEMENT SUMMARY ==========

                // I calculate the five management indicators.

                ManagementReport summary =
                        new ManagementReport(

                                count(
                                        conn,
                                        "SELECT COUNT(*) FROM risks",
                                        null
                                ),

                                count(
                                        conn,
                                        "SELECT COUNT(*) " +
                                        "FROM grc_findings WHERE " +
                                        HIGH_FINDINGS_FILTER,
                                        null
                                ),

                                count(
                                        conn,
                                        "SELECT COUNT(*) " +
                                        "FROM grc_remediation_actions WHERE " +
                                        OVERDUE_ACTIONS_FILTER,
                                        asOfDate
                                ),

                                count(
                                        conn,
                                        "SELECT COUNT(*) " +
                                        "FROM grc_remediation_actions " +
                                        "WHERE status = 'Completed'",
                                        null
                                ),

                                count(
                                        conn,
                                        AWAITING_VERIFICATION_SQL,
                                        null
                                )
                        );

                // ========== DETAILED REPORTS ==========

                // I retrieve the individual records
                // supporting the dashboard.

                List<HighPriorityFinding> findings =
                        loadFindings(conn);

                List<OverdueAction> actions =
                        loadActions(conn, asOfDate);

                List<ControlEffectiveness> controls =
                        loadControls(conn);

                // ========== TRANSACTION COMPLETION ==========

                // I complete the read transaction after
                // retrieving all sections of the report.

                conn.commit();

                // ========== OUTPUT ==========

                // I return a dated, read-only report.

                return new ManagementDashboardSnapshot(
                        asOfDate,
                        summary,
                        findings,
                        actions,
                        controls
                );

            } catch (SQLException | RuntimeException error) {

                // I roll back if report generation fails.

                try {

                    conn.rollback();

                } catch (SQLException rollbackError) {

                    error.addSuppressed(rollbackError);
                }

                throw error;
            }
        }
    }

    // ========================================================
    // 4. COUNTING DASHBOARD INDICATORS
    // ========================================================

    private int count(
            Connection conn,
            String sql,
            LocalDate reportDate) throws SQLException {

        // I use this method for my reporting totals.

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            // I only supply a reporting date when
            // the SQL query requires one.

            if (reportDate != null) {

                stmt.setString(
                        1,
                        reportDate.toString()
                );
            }

            // I retrieve the total from SQLite.

            try (ResultSet results = stmt.executeQuery()) {

                return results.next()
                        ? results.getInt(1)
                        : 0;
            }
        }
    }

    // ========================================================
    // 5. LOADING UNRESOLVED SERIOUS FINDINGS
    // ========================================================

    private List<HighPriorityFinding> loadFindings(
            Connection conn) throws SQLException {

        // ========== DECLARATIONS ==========

        List<HighPriorityFinding> findings;

        // ========== INITIALISATION ==========

        findings = new ArrayList<>();

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(FINDINGS_SQL);

             ResultSet results = stmt.executeQuery()) {

            while (results.next()) {

                // I convert each finding into a
                // management reporting record.

                HighPriorityFinding finding =
                        new HighPriorityFinding(

                                results.getInt("finding_id"),

                                results.getString(
                                        "finding_title"
                                ),

                                results.getString("severity"),

                                results.getString("status"),

                                results.getString("due_date"),

                                results.getString("owner_name")
                        );

                findings.add(finding);
            }
        }

        // ========== OUTPUT ==========

        return findings;
    }

    // ========================================================
    // 6. LOADING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    private List<OverdueAction> loadActions(
            Connection conn,
            LocalDate asOfDate) throws SQLException {

        // ========== DECLARATIONS ==========

        List<OverdueAction> actions;

        // ========== INITIALISATION ==========

        actions = new ArrayList<>();

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(ACTIONS_SQL)) {

            // I use the selected reporting date
            // to identify overdue corrective work.

            stmt.setString(
                    1,
                    asOfDate.toString()
            );

            try (ResultSet results = stmt.executeQuery()) {

                while (results.next()) {

                    OverdueAction action =
                            new OverdueAction(

                                    results.getInt("action_id"),

                                    results.getInt("finding_id"),

                                    results.getString(
                                            "action_description"
                                    ),

                                    results.getString("status"),

                                    results.getString("due_date"),

                                    results.getString(
                                            "assigned_employee"
                                    )
                            );

                    actions.add(action);
                }
            }
        }

        // ========== OUTPUT ==========

        return actions;
    }

    // ========================================================
    // 7. LOADING LATEST RECORDED CONTROL RESULTS
    // ========================================================

    private List<ControlEffectiveness> loadControls(
            Connection conn) throws SQLException {

        // ========== DECLARATIONS ==========

        List<ControlEffectiveness> controls;

        // ========== INITIALISATION ==========

        controls = new ArrayList<>();

        // ========== PROCESSING ==========

        try (PreparedStatement stmt =
                     conn.prepareStatement(CONTROLS_SQL);

             ResultSet results = stmt.executeQuery()) {

            while (results.next()) {

                // I retrieve the latest recorded
                // conclusion for each control.

                ControlEffectiveness control =
                        new ControlEffectiveness(

                                results.getInt("control_id"),

                                results.getString(
                                        "control_name"
                                ),

                                results.getString(
                                        "control_status"
                                ),

                                results.getInt("test_id"),

                                results.getString("conclusion")
                        );

                controls.add(control);
            }
        }

        // ========== OUTPUT ==========

        return controls;
    }
}
