
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - LOGIN VERIFICATION SERVICE
// FAILED-LOGIN TRACKING AND ACCOUNT LOCKOUT
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I retrieve login records and update account counters.
import com.bankguard.repository.AuthLoginRepository;

// I verify passwords using secure PBKDF2 hashing.
import com.bankguard.security.PasswordHasher;

// I handle database and SQL resource errors.
import java.sql.SQLException;
import java.io.IOException;

public class LoginService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use the repository for authentication records.
    private final AuthLoginRepository loginRepository;

    // I return a generic message for failed logins.
    private static final String INVALID_LOGIN =
            "Invalid username or password.";

    // I use a separate message when the database fails.
    private static final String LOGIN_UNAVAILABLE =
            "Authentication is temporarily unavailable.";

    // ========================================================
    // 2. REPRESENTING THE LOGIN RESULT
    // ========================================================

    // I return a verified identity only after success.
    // This result is not an authenticated session.

    public record LoginResult(
            boolean successful,
            int accountId,
            int employeeId,
            String username,
            String message
    ) {
    }

    // ========================================================
    // 3. INITIALISATION
    // ========================================================

    public LoginService() {

        // I prepare my authentication repository.
        loginRepository = new AuthLoginRepository();
    }

    // ========================================================
    // 4. VERIFYING AN EMPLOYEE LOGIN
    // ========================================================

    public LoginResult verifyLogin(
            String username,
            char[] password) {

        // ========== DECLARATIONS ==========

        String validUsername;

        AuthLoginRepository.LoginRecord account;

        boolean passwordMatches;
        int rowsUpdated;

        // ========== VALIDATION ==========

        // I reject missing usernames and passwords.
        if (username == null
                || username.isBlank()
                || password == null
                || password.length == 0) {

            return failedLogin();
        }

        // I reject unusually large credential inputs.
        if (username.length() > 50
                || password.length > 1024) {

            return failedLogin();
        }

        // ========== INITIALISATION ==========

        validUsername = username.trim();

        // ========== PROCESSING ==========

        try {

            // I retrieve the account associated
            // with the supplied username.
            account = loginRepository.findByUsername(
                    validUsername
            );

            // I reject usernames that do not exist.
            if (account == null) {

                return failedLogin();
            }

            // I reject disabled or locked accounts.
            if (!"Active".equals(account.accountStatus())) {

                return failedLogin();
            }

            // I compare the entered password to
            // the securely stored password hash.
            passwordMatches = PasswordHasher.verifyPassword(
                    password,
                    account.passwordHash()
            );

            // =================================================
            // 5. HANDLING AN INCORRECT PASSWORD
            // =================================================

            if (!passwordMatches) {

                // I record the failed attempt.
                // SQLite will lock the account after
                // the fifth incorrect attempt.
                loginRepository.recordFailedLogin(
                        account.accountId()
                );

                // I do not reveal the remaining attempts.
                return failedLogin();
            }

            // =================================================
            // 6. HANDLING A CORRECT PASSWORD
            // =================================================

            // I reset the counter after correct verification.
            // The update succeeds only if the account
            // is still Active.
            rowsUpdated = loginRepository.resetFailedLogins(
                    account.accountId()
            );

            // I reject the login if the account could
            // not be confirmed as Active during the update.
            if (rowsUpdated != 1) {

                return failedLogin();
            }

            // ========== OUTPUT ==========

            // I return the verified employee identity.
            return new LoginResult(
                    true,
                    account.accountId(),
                    account.employeeId(),
                    account.username(),
                    "Login credentials verified successfully."
            );

        } catch (SQLException | IOException e) {

            // I avoid exposing database details
            // to the person attempting to log in.
            return new LoginResult(
                    false,
                    0,
                    0,
                    null,
                    LOGIN_UNAVAILABLE
            );
        }
    }

    // ========================================================
    // 7. RETURNING A FAILED LOGIN RESULT
    // ========================================================

    private LoginResult failedLogin() {

        // I use the same response for unknown usernames,
        // incorrect passwords and inactive accounts.
        return new LoginResult(
                false,
                0,
                0,
                null,
                INVALID_LOGIN
        );
    }
}
