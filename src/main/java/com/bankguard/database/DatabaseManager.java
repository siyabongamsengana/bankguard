
package com.bankguard.database;

// ============================================================
// BANKGUARD v1.4 - DATABASE MANAGER
// AUTHENTICATION DATABASE FOUNDATION
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.io.IOException;

public class DatabaseManager {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I keep my normal BankGuard database location.
    private static final String DB_URL =
            "jdbc:sqlite:bankguard.db";

    // I allow automated tests to use another database.
    private static final String DB_URL_PROPERTY =
            "bankguard.db.url";

    // I keep my original database schema.
    private static final String SCHEMA_FILE =
            "/sql/schema.sql";

    // I preserve older risk records.
    private static final String STATUS_MIGRATION_FILE =
            "/sql/migrations/add_status.sql";

    // I preserve my risk audit history.
    private static final String AUDIT_MIGRATION_FILE =
            "/sql/migrations/add_audit_logs.sql";

    // I preserve GRC projects and tasks.
    private static final String PROJECT_MIGRATION_FILE =
            "/sql/migrations/add_grc_projects.sql";

    // I preserve controls, assessments and evidence.
    private static final String CONTROLS_MIGRATION_FILE =
            "/sql/migrations/add_controls_and_evidence.sql";

    // I preserve independent assessment reviews.
    private static final String REVIEWS_MIGRATION_FILE =
            "/sql/migrations/add_assessment_reviews.sql";

    // I preserve findings and remediation actions.
    private static final String FINDINGS_MIGRATION_FILE =
            "/sql/migrations/add_findings_and_remediation.sql";

    // I preserve remediation verification records.
    private static final String VERIFICATION_MIGRATION_FILE =
            "/sql/migrations/add_remediation_verification.sql";

    // I preserve formal finding closure records.
    private static final String CLOSURE_MIGRATION_FILE =
            "/sql/migrations/add_finding_closures.sql";

    // NEW v1.4:
    // I add the authentication database tables.
    private static final String AUTH_MIGRATION_FILE =
            "/sql/migrations/add_authentication.sql";

    // I preserve my original employee seed instruction.
    private static final String ADD_USER_FILE =
            "/sql/users/add_user.sql";

    // ========================================================
    // 2. CONNECTING TO MY DATABASE
    // ========================================================

    public static Connection connect() throws SQLException {

        // ========== DECLARATIONS ==========

        Connection connection;
        String databaseUrl;

        // ========== INITIALISATION ==========

        // I check whether a separate test database
        // has been specified.
        databaseUrl = System.getProperty(
                DB_URL_PROPERTY,
                DB_URL
        );

        // ========== VALIDATION ==========

        if (databaseUrl.isBlank()) {

            throw new SQLException(
                    "Database URL cannot be empty.");
        }

        // ========== PROCESSING ==========

        // I connect to my selected SQLite database.
        connection = DriverManager.getConnection(databaseUrl);

        // I enable foreign key checks for every connection.
        try (Statement stmt = connection.createStatement()) {

            stmt.execute("PRAGMA foreign_keys = ON");

        } catch (SQLException e) {

            connection.close();
            throw e;
        }

        // ========== OUTPUT ==========

        return connection;
    }

    // ========================================================
    // 3. EXECUTING SQL RESOURCE FILES
    // ========================================================

    private static void executeSqlFile(
            Connection conn,
            String filePath)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        String sqlContent;
        String[] sqlStatements;
        StringBuilder cleanSql;

        // ========== INITIALISATION ==========

        sqlContent = SqlLoader.loadSql(filePath);
        cleanSql = new StringBuilder();

        // ========== PROCESSING ==========

        // I remove full-line comments from my SQL.
        for (String line : sqlContent.split("\\R")) {

            if (!line.stripLeading().startsWith("--")) {

                cleanSql.append(line).append("\n");
            }
        }

        // I split my simple SQL migration statements.
        sqlStatements = cleanSql.toString().split(";");

        try (Statement stmt = conn.createStatement()) {

            for (String sql : sqlStatements) {

                if (!sql.isBlank()) {

                    stmt.execute(sql);
                }
            }
        }
    }

    // ========================================================
    // 4. LOADING MY ORIGINAL DATABASE SCHEMA
    // ========================================================

    private static void loadSchema(Connection conn)
            throws SQLException, IOException {

        // I create my original employee and risk tables.
        executeSqlFile(conn, SCHEMA_FILE);
    }

    // ========================================================
    // 5. UPGRADING OLDER RISK RECORDS
    // ========================================================

    private static void ensureStatusColumn(Connection conn)
            throws SQLException, IOException {

        // ========== DECLARATIONS ==========

        boolean statusExists;
        String sql;

        // ========== INITIALISATION ==========

        statusExists = false;

        // ========== PROCESSING ==========

        // I check whether the status column exists.
        try (Statement stmt = conn.createStatement();
             ResultSet results =
                     stmt.executeQuery(
                             "PRAGMA table_info(risks)")) {

            while (results.next()) {

                if ("status".equalsIgnoreCase(
                        results.getString("name"))) {

                    statusExists = true;
                    break;
                }
            }
        }

        // I only add the column when it is missing.
        if (!statusExists) {

            sql = SqlLoader.loadSql(STATUS_MIGRATION_FILE);

            try (Statement stmt = conn.createStatement()) {

                stmt.execute(sql);
            }
        }
    }

    // ========================================================
    // 6. CREATING THE RISK AUDIT TABLES
    // ========================================================

    private static void ensureAuditTable(Connection conn)
            throws SQLException, IOException {

        // I preserve risk ownership and status changes.
        executeSqlFile(conn, AUDIT_MIGRATION_FILE);
    }

    // ========================================================
    // 7. CREATING THE GRC PROJECT TABLES
    // ========================================================

    private static void ensureProjectTables(Connection conn)
            throws SQLException, IOException {

        // I preserve my projects and their tasks.
        executeSqlFile(conn, PROJECT_MIGRATION_FILE);
    }

    // ========================================================
    // 8. CREATING CONTROL AND EVIDENCE TABLES
    // ========================================================

    private static void ensureControlTables(Connection conn)
            throws SQLException, IOException {

        // I preserve controls, tests and evidence.
        executeSqlFile(conn, CONTROLS_MIGRATION_FILE);
    }

    // ========================================================
    // 9. CREATING INDEPENDENT ASSESSMENT REVIEWS
    // ========================================================

    private static void ensureAssessmentReviewTables(
            Connection conn)
            throws SQLException, IOException {

        // I preserve assessment approval records.
        executeSqlFile(conn, REVIEWS_MIGRATION_FILE);
    }

    // ========================================================
    // 10. CREATING FINDINGS AND REMEDIATION TABLES
    // ========================================================

    private static void ensureFindingsTables(Connection conn)
            throws SQLException, IOException {

        // I preserve findings and corrective actions.
        executeSqlFile(conn, FINDINGS_MIGRATION_FILE);
    }

    // ========================================================
    // 11. CREATING REMEDIATION VERIFICATION TABLES
    // ========================================================

    private static void ensureVerificationTables(
            Connection conn)
            throws SQLException, IOException {

        // I preserve independent verification decisions.
        executeSqlFile(conn, VERIFICATION_MIGRATION_FILE);
    }

    // ========================================================
    // 12. CREATING FORMAL FINDING CLOSURE TABLES
    // ========================================================

    private static void ensureClosureTables(Connection conn)
            throws SQLException, IOException {

        // I preserve closure decisions and records.
        executeSqlFile(conn, CLOSURE_MIGRATION_FILE);
    }

    // ========================================================
    // 13. CREATING AUTHENTICATION TABLES - NEW v1.4
    // ========================================================

    private static void ensureAuthenticationTables(
            Connection conn)
            throws SQLException, IOException {

        // I create the tables for login accounts,
        // security roles and account-role relationships.
        //
        // I do not change existing employee IDs.
        // I do not create any passwords automatically.

        executeSqlFile(conn, AUTH_MIGRATION_FILE);
    }

    // ========================================================
    // 14. PREPARING MY DATABASE
    // ========================================================

    private static synchronized void ensureProjectOwnership(Connection conn)
            throws SQLException, IOException {
        try (Statement statement = conn.createStatement();
             ResultSet columns = statement.executeQuery(
                     "SELECT 1 FROM pragma_table_info('grc_projects') WHERE name = 'owner_account_id'")) {
            if (columns.next()) {
                return;
            }
        }
        executeSqlFile(conn, "/sql/migrations/v015_project_ownership.sql");
    }

    public boolean createTables() {

        // ========== DECLARATIONS ==========

        String addUserSql;

        // ========== PROCESSING ==========

        try (Connection conn = connect()) {

            // I prepare my original database schema.
            loadSchema(conn);

            // I upgrade my older risk records.
            ensureStatusColumn(conn);

            // I preserve risk audit history.
            ensureAuditTable(conn);

            // I prepare my GRC Project Workspace.
            ensureProjectTables(conn);

            // I prepare security controls and evidence.
            ensureControlTables(conn);

            // I prepare assessment reviews.
            ensureAssessmentReviewTables(conn);

            // I prepare findings and remediation.
            ensureFindingsTables(conn);

            // I prepare independent verification.
            ensureVerificationTables(conn);

            // I prepare formal finding closure.
            ensureClosureTables(conn);

            // NEW v1.4:
            // I create my authentication tables.
            ensureAuthenticationTables(conn);
            ensureProjectOwnership(conn);
            executeSqlFile(conn, "/sql/migrations/v016_project_work.sql");
            executeSqlFile(conn, "/sql/migrations/v017_project_members.sql");
            executeSqlFile(conn, "/sql/migrations/v018_workspace.sql");
            executeSqlFile(conn, "/sql/migrations/v019_project_reviews.sql");
            executeSqlFile(conn, "/sql/migrations/v020_scenario_selection.sql");
            executeSqlFile(conn, "/sql/migrations/v021_project_documents.sql");
            executeSqlFile(conn, "/sql/migrations/v022_project_lifecycle.sql");
            executeSqlFile(conn, "/sql/migrations/v023_project_assignments.sql");
            executeSqlFile(conn, "/sql/migrations/v024_risk_acceptance.sql");
            executeSqlFile(conn, "/sql/migrations/v025_domain_registers.sql");
            executeSqlFile(conn, "/sql/migrations/v026_review_file_grants.sql");
            executeSqlFile(conn, "/sql/migrations/v027_simulation_attempts.sql");

            // I preserve my original fictional employee.
            addUserSql = SqlLoader.loadSql(ADD_USER_FILE);

            try (Statement stmt = conn.createStatement()) {

                stmt.executeUpdate(addUserSql);
            }

            // ========== OUTPUT ==========

            System.out.println(
                    "BankGuard database created successfully!");

            return true;

        } catch (SQLException | IOException e) {

            System.out.println(
                    "Database error: " + e.getMessage());

            return false;
        }
    }
}

