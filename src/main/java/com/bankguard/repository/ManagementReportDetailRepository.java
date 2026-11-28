
package com.bankguard.repository;

// ============================================================
// BANKGUARD v1.3 - MANAGEMENT REPORT DETAIL REPOSITORY
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my database connection to retrieve detailed
// findings, remediation actions and control assessments.

import com.bankguard.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class ManagementReportDetailRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I retrieve unresolved High and Critical findings.
    // I include the employee responsible for each finding.

    private static final String HIGH_PRIORITY_FINDINGS_SQL =
            "SELECT f.finding_id, " +
            "f.finding_title, " +
            "f.severity, " +
            "f.status, " +
            "f.due_date, " +
            "u.name AS owner_name " +
            "FROM grc_findings f " +
            "JOIN users u ON f.owner_id = u.user_id " +
            "WHERE f.severity IN ('High', 'Critical') " +
            "AND f.status <> 'Closed' " +
            "ORDER BY " +
            "CASE f.severity " +
            "WHEN 'Critical' THEN 1 " +
            "WHEN 'High' THEN 2 " +
            "ELSE 3 END, " +
            "f.due_date ASC";

    // I retrieve corrective actions that are overdue
    // and have not been completed.

    private static final String OVERDUE_ACTIONS_SQL =
            "SELECT a.action_id, " +
            "a.finding_id, " +
            "a.action_description, " +
            "a.status, " +
            "a.due_date, " +
            "u.name AS assigned_employee " +
            "FROM grc_remediation_actions a " +
            "JOIN users u ON a.assigned_to = u.user_id " +
            "WHERE a.status <> 'Completed' " +
            "AND date(a.due_date) < date('now') " +
            "ORDER BY a.due_date ASC";

    // I retrieve the latest assessment of each control.
    // A control can have several assessments over time,
    // so I use the highest test ID as the latest record.

    private static final String CONTROL_EFFECTIVENESS_SQL =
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
    // 2. DEFINING HIGH-PRIORITY FINDING DETAILS
    // ========================================================

    // I use this record to hold one finding
    // returned from my management report.

    public record HighPriorityFinding(

            int findingId,

            String findingTitle,

            String severity,

            String status,

            String dueDate,

            String ownerName

    ) {
    }

    // ========================================================
    // 3. DEFINING OVERDUE ACTION DETAILS
    // ========================================================

    // I use this record to identify corrective work
    // that management needs to follow up.

    public record OverdueAction(

            int actionId,

            int findingId,

            String description,

            String status,

            String dueDate,

            String assignedEmployee

    ) {
    }

    // ========================================================
    // 4. DEFINING CONTROL EFFECTIVENESS DETAILS
    // ========================================================

    // I use this record to hold the latest recorded
    // assessment conclusion for a security control.

    public record ControlEffectiveness(

            int controlId,

            String controlName,

            String controlStatus,

            int latestTestId,

            String conclusion

    ) {
    }

    // ========================================================
    // 5. RETRIEVING HIGH-PRIORITY FINDINGS
    // ========================================================

    public List<HighPriorityFinding> getHighPriorityFindings()
            throws SQLException {

        // ========== DECLARATIONS ==========

        List<HighPriorityFinding> findings;

        // ========== INITIALISATION ==========

        findings = new ArrayList<>();

        // ========== PROCESSING ==========

        // I retrieve unresolved High and Critical findings
        // and include the name of the responsible employee.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     HIGH_PRIORITY_FINDINGS_SQL);
             ResultSet results = stmt.executeQuery()) {

            while (results.next()) {

                HighPriorityFinding finding =
                        new HighPriorityFinding(

                                results.getInt("finding_id"),

                                results.getString("finding_title"),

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
    // 6. RETRIEVING OVERDUE REMEDIATION ACTIONS
    // ========================================================

    public List<OverdueAction> getOverdueActions()
            throws SQLException {

        // ========== DECLARATIONS ==========

        List<OverdueAction> actions;

        // ========== INITIALISATION ==========

        actions = new ArrayList<>();

        // ========== PROCESSING ==========

        // I retrieve incomplete corrective actions
        // whose deadlines have already passed.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     OVERDUE_ACTIONS_SQL);
             ResultSet results = stmt.executeQuery()) {

            while (results.next()) {

                OverdueAction action =
                        new OverdueAction(

                                results.getInt("action_id"),

                                results.getInt("finding_id"),

                                results.getString(
                                        "action_description"),

                                results.getString("status"),

                                results.getString("due_date"),

                                results.getString(
                                        "assigned_employee")
                        );

                actions.add(action);
            }
        }

        // ========== OUTPUT ==========

        return actions;
    }

    // ========================================================
    // 7. RETRIEVING CONTROL EFFECTIVENESS
    // ========================================================

    public List<ControlEffectiveness> getControlEffectiveness()
            throws SQLException {

        // ========== DECLARATIONS ==========

        List<ControlEffectiveness> controls;

        // ========== INITIALISATION ==========

        controls = new ArrayList<>();

        // ========== PROCESSING ==========

        // I retrieve every registered control.
        // I include the latest recorded test conclusion.
        // Controls without assessments appear as Not Tested.

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt = conn.prepareStatement(
                     CONTROL_EFFECTIVENESS_SQL);
             ResultSet results = stmt.executeQuery()) {

            while (results.next()) {

                ControlEffectiveness control =
                        new ControlEffectiveness(

                                results.getInt("control_id"),

                                results.getString("control_name"),

                                results.getString("control_status"),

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