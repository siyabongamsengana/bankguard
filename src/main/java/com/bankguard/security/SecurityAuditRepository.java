
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURITY AUDIT REPOSITORY
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public final class SecurityAuditRepository {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I define the security events BankGuard records.
    public enum EventType {

        ACCOUNT_CREATED,
        ROLE_ASSIGNED,
        ACCOUNT_DISABLED,
        ACCOUNT_UNLOCKED,
        PASSWORD_RESET
    }

    private static final String INSERT_AUDIT_LOG = """
            INSERT INTO security_audit_logs (
                event_type,
                actor_account_id,
                target_account_id,
                event_details
            )
            VALUES (?, ?, ?, ?)
            """;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public SecurityAuditRepository() {

        // I use this repository to record
        // employee account security events.
    }

    // ========================================================
    // 3. RECORDING SECURITY AUDIT EVIDENCE
    // ========================================================

    public void recordEvent(
            Connection conn,
            EventType eventType,
            int actorAccountId,
            int targetAccountId,
            String details) throws SQLException {

        // ========== VALIDATION ==========

        if (conn == null || eventType == null) {

            throw new IllegalArgumentException(
                    "Audit connection and event are required."
            );
        }

        if (actorAccountId <= 0 || targetAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Valid account IDs are required."
            );
        }

        if (details == null
                || details.isBlank()
                || details.length() > 150) {

            throw new IllegalArgumentException(
                    "Valid audit details are required."
            );
        }

        // ========== PROCESSING ==========

        // I use the same connection as the
        // administrator's database transaction.
        try (PreparedStatement stmt =
                     conn.prepareStatement(INSERT_AUDIT_LOG)) {

            stmt.setString(1, eventType.name());
            stmt.setInt(2, actorAccountId);
            stmt.setInt(3, targetAccountId);
            stmt.setString(4, details);

            // ========== VALIDATION ==========

            // I require the audit record to be saved.
            if (stmt.executeUpdate() != 1) {

                throw new SQLException(
                        "Security audit record was not saved."
                );
            }
        }
    }
}
