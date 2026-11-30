
package com.bankguard.ui;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATED APPLICATION MENU
// PART 16 - ADMINISTRATOR PASSWORD RESET INTEGRATION
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use the BankGuard authentication and security services.
import com.bankguard.security.AuthorizationService;
import com.bankguard.security.Permission;
import com.bankguard.security.SecuredGrcActions;
import com.bankguard.security.SecurityRole;
import com.bankguard.security.SessionManager;

// I use my administrator service to manage accounts.
import com.bankguard.service.AccountAdminService;

// I use the console to read passwords securely.
import java.io.Console;
import java.util.Arrays;
import java.util.Scanner;

public final class AuthenticationMenu {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    private final Scanner input;

    private final SessionManager sessions;
    private final AuthorizationService authorization;
    private final SecuredGrcActions grcActions;
    private final AccountAdminService accountAdmin;

    private final SecuredGrcWorkspaceMenu grcWorkspace;
    private final ProjectWorkspaceMenu projectWorkspace;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AuthenticationMenu(Scanner input) {

        // ========== VALIDATION ==========

        if (input == null) {

            throw new IllegalArgumentException(
                    "Input reader is required."
            );
        }

        // ========== INITIALISATION ==========

        this.input = input;

        // I share one session manager with all
        // authenticated BankGuard workspaces.
        sessions = new SessionManager();

        authorization = new AuthorizationService(sessions);

        grcActions = new SecuredGrcActions(sessions);

        accountAdmin = new AccountAdminService(sessions);

        grcWorkspace = new SecuredGrcWorkspaceMenu(
                input,
                sessions
        );

        projectWorkspace = new ProjectWorkspaceMenu(
                input,
                sessions
        );
    }

    // ========================================================
    // 3. STARTING BANKGUARD
    // ========================================================

    public void start() {

        // ========== DECLARATIONS ==========

        boolean running;
        String choice;

        // ========== INITIALISATION ==========

        running = true;

        // ========== PROCESSING ==========

        try {

            while (running) {

                // I require login before displaying
                // the authenticated application menu.
                if (!sessions.isAuthenticated()) {

                    displayLoginMenu();

                    choice = readText("Choose an option: ");

                    switch (choice) {

                        case "1" -> login();

                        case "2" -> running = false;

                        default -> System.out.println(
                                "Invalid option."
                        );
                    }

                    continue;
                }

                displayAuthenticatedMenu();

                choice = readText("Choose an option: ");

                try {

                    switch (choice) {

                        case "1" -> displayIdentity();

                        case "2" -> openGrcWorkspace();

                        case "3" -> openProjectWorkspace();

                        case "4" -> reviewAssessment();

                        case "5" -> verifyRemediation();

                        case "6" -> closeFinding();

                        case "7" -> registerAccount();

                        case "8" -> assignRole();

                        case "9" -> disableAccount();

                        case "10" -> unlockAccount();

                        case "11" -> resetPassword();

                        case "12" -> logout();

                        case "13" -> running = false;

                        default -> System.out.println(
                                "Invalid option."
                        );
                    }

                } catch (SecurityException e) {

                    // I deny unauthorised operations.
                    System.out.println(
                            "Access denied: " + e.getMessage()
                    );

                } catch (IllegalArgumentException e) {

                    System.out.println(
                            "Invalid request: " + e.getMessage()
                    );
                }
            }

        } finally {

            // I invalidate the current session
            // when the employee exits BankGuard.
            sessions.logout();
        }

        System.out.println(
                "BankGuard session ended."
        );
    }

    // ========================================================
    // 4. DISPLAYING THE LOGIN MENU
    // ========================================================

    private void displayLoginMenu() {

        System.out.println();

        System.out.println(
                "========== BANKGUARD LOGIN =========="
        );

        System.out.println("1. Sign in");
        System.out.println("2. Exit BankGuard");

        System.out.println(
                "====================================="
        );
    }

    // ========================================================
    // 5. DISPLAYING THE AUTHENTICATED MENU
    // ========================================================

    private void displayAuthenticatedMenu() {

        System.out.println();

        System.out.println(
                "========== BANKGUARD SECURITY =========="
        );

        System.out.println("1. View signed-in employee");

        System.out.println("2. Open GRC workspace");

        System.out.println("3. Open GRC project workspace");

        System.out.println("4. Review control assessment");

        System.out.println("5. Verify remediation");

        System.out.println("6. Close verified finding");

        System.out.println("7. Register employee login (ADMIN)");

        System.out.println("8. Assign security role (ADMIN)");

        System.out.println("9. Disable account (ADMIN)");

        System.out.println("10. Unlock account (ADMIN)");

        System.out.println("11. Reset employee password (ADMIN)");

        System.out.println("12. Logout");

        System.out.println("13. Exit");

        System.out.println(
                "========================================"
        );
    }

    // ========================================================
    // 6. SIGNING IN
    // ========================================================

    private void login() {

        // ========== DECLARATIONS ==========

        String username;
        char[] password;
        boolean successful;

        // ========== INPUT ==========

        username = readText("Username: ");

        password = readPassword("Password: ");

        // ========== VALIDATION ==========

        if (password == null) {

            System.out.println(
                    "Secure password input is unavailable. "
                    + "Use a compatible terminal."
            );

            return;
        }

        // ========== PROCESSING ==========

        try {

            successful = sessions.login(
                    username,
                    password
            );

            // ========== OUTPUT ==========

            if (successful) {

                System.out.println(
                        "Login successful."
                );

            } else {

                // I do not reveal whether the username,
                // password or account status caused failure.
                System.out.println(
                        "Login unsuccessful. Check your "
                        + "credentials or contact an administrator."
                );
            }

        } finally {

            // I clear the temporary password array.
            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 7. VIEWING THE SIGNED-IN EMPLOYEE
    // ========================================================

    private void displayIdentity() {

        // ========== DECLARATIONS ==========

        SessionManager.Identity identity;

        // ========== PROCESSING ==========

        identity = sessions.currentIdentity();

        // ========== VALIDATION ==========

        if (identity == null) {

            System.out.println(
                    "No active authentication session."
            );

            return;
        }

        // ========== OUTPUT ==========

        System.out.println();

        System.out.println(
                "Employee ID: " + identity.employeeId()
        );

        System.out.println(
                "Username: " + identity.username()
        );

        System.out.println(
                "Account ID: " + identity.accountId()
        );
    }

    // ========================================================
    // 8. OPENING THE GRC WORKSPACE
    // ========================================================

    private void openGrcWorkspace() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        grcWorkspace.start();
    }

    // ========================================================
    // 9. OPENING THE GRC PROJECT WORKSPACE
    // ========================================================

    private void openProjectWorkspace() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VIEW_GRC_RECORDS
        );

        // ========== PROCESSING ==========

        projectWorkspace.start();
    }

    // ========================================================
    // 10. REVIEWING A CONTROL ASSESSMENT
    // ========================================================

    private void reviewAssessment() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.REVIEW_ASSESSMENT
        );

        // ========== INPUT ==========

        int assessmentId = readPositiveInt(
                "Assessment test ID: "
        );

        String decision = readText(
                "Decision (Approved/Rejected): "
        );

        String evidence = readText(
                "Evidence assessment: "
        );

        String notes = readText(
                "Review notes: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                grcActions.reviewAssessment(
                        assessmentId,
                        decision,
                        evidence,
                        notes
                )
        );
    }

    // ========================================================
    // 11. VERIFYING REMEDIATION
    // ========================================================

    private void verifyRemediation() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.VERIFY_REMEDIATION
        );

        // ========== INPUT ==========

        int findingId = readPositiveInt(
                "Finding ID: "
        );

        String decision = readText(
                "Decision (Verified/Rejected): "
        );

        String evidence = readText(
                "Evidence assessment: "
        );

        String notes = readText(
                "Verification notes: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                grcActions.verifyRemediation(
                        findingId,
                        decision,
                        evidence,
                        notes
                )
        );
    }

    // ========================================================
    // 12. CLOSING A VERIFIED FINDING
    // ========================================================

    private void closeFinding() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.CLOSE_FINDING
        );

        // ========== INPUT ==========

        int findingId = readPositiveInt(
                "Finding ID: "
        );

        String notes = readText(
                "Closure justification: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                grcActions.closeFinding(
                        findingId,
                        notes
                )
        );
    }

    // ========================================================
    // 13. REGISTERING AN EMPLOYEE LOGIN ACCOUNT
    // ========================================================

    private void registerAccount() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );

        // ========== INPUT ==========

        int employeeId = readPositiveInt(
                "Existing employee ID: "
        );

        String username = readText(
                "New username: "
        );

        char[] password = readPassword(
                "New account password: "
        );

        if (password == null) {

            System.out.println(
                    "Secure password input is unavailable."
            );

            return;
        }

        // ========== PROCESSING ==========

        try {

            System.out.println(
                    accountAdmin.registerAccount(
                            employeeId,
                            username,
                            password
                    )
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 14. ASSIGNING AN EMPLOYEE SECURITY ROLE
    // ========================================================

    private void assignRole() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );

        // ========== INPUT ==========

        int accountId = readPositiveInt(
                "Target account ID: "
        );

        System.out.println(
                "Available security roles:"
        );

        for (SecurityRole role :
                SecurityRole.values()) {

            System.out.println(
                    "- " + role.name()
            );
        }

        String roleInput = readText(
                "Security role: "
        );

        // ========== PROCESSING ==========

        try {

            SecurityRole role = SecurityRole.valueOf(
                    roleInput.toUpperCase()
            );

            System.out.println(
                    accountAdmin.assignRole(
                            accountId,
                            role
                    )
            );

        } catch (IllegalArgumentException e) {

            System.out.println(
                    "Invalid security role."
            );
        }
    }

    // ========================================================
    // 15. DISABLING AN ACCOUNT
    // ========================================================

    private void disableAccount() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );

        // ========== INPUT ==========

        int accountId = readPositiveInt(
                "Account ID to disable: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                accountAdmin.disableAccount(accountId)
        );
    }

    // ========================================================
    // 16. UNLOCKING AN ACCOUNT
    // ========================================================

    private void unlockAccount() {

        // ========== VALIDATION ==========

        authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );

        // ========== INPUT ==========

        int accountId = readPositiveInt(
                "Account ID to unlock: "
        );

        // ========== PROCESSING ==========

        System.out.println(
                accountAdmin.unlockAccount(accountId)
        );
    }

    // ========================================================
    // 17. RESETTING AN EMPLOYEE PASSWORD
    // ========================================================

    private void resetPassword() {

        // ========== DECLARATIONS ==========

        int accountId;

        char[] newPassword;
        char[] confirmation;

        // ========== VALIDATION ==========

        // I require administrator permission before
        // asking for the new password.
        authorization.requirePermission(
                Permission.MANAGE_ACCOUNTS
        );

        // ========== INPUT ==========

        accountId = readPositiveInt(
                "Account ID to reset: "
        );

        newPassword = null;
        confirmation = null;

        try {

            newPassword = readPassword(
                    "New password: "
            );

            if (newPassword == null) {

                System.out.println(
                        "Secure password input is unavailable."
                );

                return;
            }

            confirmation = readPassword(
                    "Confirm new password: "
            );

            if (confirmation == null) {

                System.out.println(
                        "Password confirmation was cancelled."
                );

                return;
            }

            // ========== VALIDATION ==========

            // I check that both password entries match.
            if (!Arrays.equals(
                    newPassword,
                    confirmation
            )) {

                System.out.println(
                        "Passwords do not match."
                );

                return;
            }

            // ========== PROCESSING ==========

            // My administrator service hashes the new
            // password and records the reset in SQLite.
            System.out.println(
                    accountAdmin.resetPassword(
                            accountId,
                            newPassword
                    )
            );

        } finally {

            // I clear both temporary password arrays.
            if (newPassword != null) {

                Arrays.fill(newPassword, '\0');
            }

            if (confirmation != null) {

                Arrays.fill(confirmation, '\0');
            }
        }
    }

    // ========================================================
    // 18. LOGGING OUT
    // ========================================================

    private void logout() {

        // I invalidate the signed-in employee session.
        sessions.logout();

        System.out.println(
                "Logged out successfully."
        );
    }

    // ========================================================
    // 19. READING TEXT INPUT
    // ========================================================

    private String readText(String message) {

        // ========== INPUT ==========

        System.out.print(message);

        // ========== OUTPUT ==========

        return input.nextLine().trim();
    }

    // ========================================================
    // 20. READING POSITIVE NUMBERS
    // ========================================================

    private int readPositiveInt(String message) {

        // ========== DECLARATIONS ==========

        String value;
        int number;

        // ========== INPUT ==========

        value = readText(message);

        // ========== VALIDATION ==========

        try {

            number = Integer.parseInt(value);

            if (number > 0) {

                return number;
            }

        } catch (NumberFormatException ignored) {

            // I reject invalid whole-number input.
        }

        throw new IllegalArgumentException(
                "Enter a positive whole number."
        );
    }

    // ========================================================
    // 21. READING PASSWORDS SECURELY
    // ========================================================

    private char[] readPassword(String message) {

        // ========== DECLARATIONS ==========

        Console console;

        // ========== INITIALISATION ==========

        console = System.console();

        // ========== VALIDATION ==========

        // I never accept visible password input.
        if (console == null) {

            return null;
        }

        // ========== OUTPUT ==========

        return console.readPassword(message);
    }
}
