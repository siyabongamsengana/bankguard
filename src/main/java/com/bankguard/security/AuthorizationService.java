
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - ROLE-BASED AUTHORISATION SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my BankGuard database to check assigned roles.
import com.bankguard.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class AuthorizationService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use the application's existing session manager.
    private final SessionManager sessions;

    // I define which permissions belong to each role.
    private static final Map<SecurityRole, Set<Permission>>
            ROLE_PERMISSIONS = createPermissions();

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AuthorizationService(SessionManager sessions) {

        // I do not allow authorisation without
        // a session manager.
        if (sessions == null) {

            throw new IllegalArgumentException(
                    "Session manager is required."
            );
        }

        this.sessions = sessions;
    }

    // ========================================================
    // 3. DEFINING ROLE PERMISSIONS
    // ========================================================

    private static Map<SecurityRole, Set<Permission>>
            createPermissions() {

        // ========== DECLARATIONS ==========

        Map<SecurityRole, Set<Permission>> permissions;

        // ========== INITIALISATION ==========

        permissions = new EnumMap<>(SecurityRole.class);

        // ========== PROCESSING ==========

        permissions.put(
                SecurityRole.RISK_ANALYST,
                EnumSet.of(
                        Permission.VIEW_GRC_RECORDS,
                        Permission.REGISTER_RISK,
                        Permission.RECORD_ASSESSMENT,
                        Permission.REGISTER_EVIDENCE
                )
        );

        permissions.put(
                SecurityRole.IT_OPERATIONS_MANAGER,
                EnumSet.of(
                        Permission.VIEW_GRC_RECORDS,
                        Permission.MANAGE_REMEDIATION
                )
        );

        permissions.put(
                SecurityRole.INDEPENDENT_REVIEWER,
                EnumSet.of(
                        Permission.VIEW_GRC_RECORDS,
                        Permission.REVIEW_ASSESSMENT,
                        Permission.VERIFY_REMEDIATION
                )
        );

        permissions.put(
                SecurityRole.INTERNAL_AUDITOR,
                EnumSet.of(
                        Permission.VIEW_GRC_RECORDS,
                        Permission.VIEW_GRC_AUDIT
                )
        );

        permissions.put(
                SecurityRole.CRO,
                EnumSet.of(
                        Permission.VIEW_GRC_RECORDS,
                        Permission.CLOSE_FINDING,
                        Permission.APPROVE_RISK_DECISION
                )
        );

        permissions.put(
                SecurityRole.ADMIN,
                EnumSet.of(
                        Permission.MANAGE_ACCOUNTS
                )
        );

        // ========== OUTPUT ==========

        return Map.copyOf(permissions);
    }

    // ========================================================
    // 4. CHECKING THE SIGNED-IN EMPLOYEE'S PERMISSION
    // ========================================================

    public boolean hasPermission(Permission permission) {

        // ========== DECLARATIONS ==========

        SessionManager.Identity identity;
        String sql;

        // ========== VALIDATION ==========

        if (permission == null) {

            return false;
        }

        // I retrieve the identity from the real session.
        identity = sessions.currentIdentity();

        // I reject anyone without a valid session.
        if (identity == null) {

            return false;
        }

        // ========== INITIALISATION ==========

        sql = """
                SELECT r.role_name
                FROM auth_accounts a
                JOIN auth_account_roles ar
                    ON ar.account_id = a.account_id
                JOIN auth_roles r
                    ON r.role_id = ar.role_id
                WHERE a.account_id = ?
                  AND a.employee_id = ?
                  AND a.account_status = 'Active'
                """;

        // ========== PROCESSING ==========

        try (Connection conn = DatabaseManager.connect();
             PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, identity.accountId());
            stmt.setInt(2, identity.employeeId());

            try (ResultSet results = stmt.executeQuery()) {

                while (results.next()) {

                    // ========== DECLARATIONS ==========

                    SecurityRole role;

                    // ========== PROCESSING ==========

                    try {

                        role = SecurityRole.valueOf(
                                results.getString("role_name")
                        );

                    } catch (IllegalArgumentException e) {

                        // I never grant permissions
                        // to an unrecognised role.
                        continue;
                    }

                    if (ROLE_PERMISSIONS.getOrDefault(
                            role,
                            Set.of()
                    ).contains(permission)) {

                        // ========== OUTPUT ==========

                        return true;
                    }
                }
            }

        } catch (SQLException e) {

            // I reject access if the database fails.
            return false;
        }

        // ========== OUTPUT ==========

        // I deny access unless a valid role was found.
        return false;
    }

    // ========================================================
    // 5. ENFORCING ACCESS CONTROL
    // ========================================================

    public SessionManager.Identity requirePermission(
            Permission permission) {

        // ========== VALIDATION ==========

        // I stop the operation if permission is missing.
        if (!hasPermission(permission)) {

            throw new SecurityException(
                    "Access denied. Required permission: "
                    + permission
            );
        }

        // ========== OUTPUT ==========

        // I obtain the verified employee from the
        // session rather than accepting a typed ID.
        SessionManager.Identity identity =
                sessions.currentIdentity();

        if (identity == null) {

            throw new SecurityException(
                    "The authentication session has expired."
            );
        }

        return identity;
    }
}
