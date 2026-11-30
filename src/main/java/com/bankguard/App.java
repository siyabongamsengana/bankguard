
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - MAIN APPLICATION
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my existing SQLite database manager.
import com.bankguard.database.DatabaseManager;

// I prepare the authentication tables and security roles.
import com.bankguard.security.SecuritySetup;

// I use my first-administrator setup.
import com.bankguard.security.AdminBootstrap;

// I start the authenticated BankGuard menu.
import com.bankguard.ui.AuthenticationMenu;

import java.sql.SQLException;
import java.util.Scanner;

public final class App {

    // ========================================================
    // 1. INITIALISATION
    // ========================================================

    private App() {

        // I do not need to create an App object.
    }

    // ========================================================
    // 2. STARTING BANKGUARD
    // ========================================================

    public static void main(String[] args) {

        // ========== DECLARATIONS ==========

        DatabaseManager databaseManager;
        boolean databaseReady;
        boolean bootstrapRequested;

        // ========== INITIALISATION ==========

        databaseManager = new DatabaseManager();

        bootstrapRequested = args != null
                && args.length == 1
                && "--bootstrap-admin".equals(args[0]);

        // ========== VALIDATION ==========

        // I reject unknown command-line arguments.
        if (args != null && args.length > 0
                && !bootstrapRequested) {

            System.out.println(
                    "Invalid startup option."
            );

            return;
        }

        // ========== PROCESSING ==========

        // I create and upgrade the existing
        // BankGuard database tables first.
        databaseReady = databaseManager.createTables();

        if (!databaseReady) {

            System.out.println(
                    "BankGuard could not start. "
                    + "Check database setup."
            );

            return;
        }

        // ========== SECURITY SETUP ==========

        try {

            // I initialise authentication roles,
            // security audit logs and session versions.
            //
            // I must do this before allowing login.
            SecuritySetup.initialiseRoles();

        } catch (SQLException e) {

            System.out.println(
                    "BankGuard security setup failed. "
                    + "The application will not start."
            );

            return;
        }

        // ========== ADMINISTRATOR BOOTSTRAP ==========

        if (bootstrapRequested) {

            // I only run this when the special
            // administrator setup option is supplied.
            AdminBootstrap.run();

            return;
        }

        // ========== AUTHENTICATED APPLICATION ==========

        // I start BankGuard's local console interface
        // after its database and security setup succeed.
        Scanner input = new Scanner(System.in);

        try {

            AuthenticationMenu authenticationMenu =
                    new AuthenticationMenu(input);

            authenticationMenu.start();

        } finally {

            input.close();
        }
    }
}




