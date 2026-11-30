
package com.bankguard.service;

// ============================================================
// BANKGUARD v1.4 - AUTHENTICATION ACCOUNT SERVICE
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my repository to save authentication accounts.
import com.bankguard.repository.AuthAccountRepository;

// I use secure password hashing before database storage.
import com.bankguard.security.PasswordHasher;

// I handle database and SQL resource errors.
import java.sql.SQLException;
import java.io.IOException;

public class AuthAccountService {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use my repository for account database operations.
    private final AuthAccountRepository accountRepository;

    // ========================================================
    // 2. INITIALISATION
    // ========================================================

    public AuthAccountService() {

        // I prepare the authentication account repository.
        accountRepository = new AuthAccountRepository();
    }

    // ========================================================
    // 3. REGISTERING AN EMPLOYEE ACCOUNT
    // ========================================================

    // I will only expose this operation through an
    // authorised administrator workflow in a later part.
    // I do not provide public self-registration.

    public String registerAccount(
            int employeeId,
            String username,
            char[] password) {

        // ========== DECLARATIONS ==========

        String validUsername;
        String passwordHash;

        int rowsInserted;

        // ========== VALIDATION ==========

        // I require an existing employee identifier.
        if (employeeId <= 0) {

            return "Invalid employee ID.";
        }

        // I require a username.
        if (username == null || username.isBlank()) {

            return "Username is required.";
        }

        // I remove unnecessary spaces around usernames.
        validUsername = username.trim();

        // I only allow supported username characters.
        // A username must begin with a letter.
        if (!validUsername.matches(
                "[A-Za-z][A-Za-z0-9._-]{2,49}")) {

            return "Username must contain 3 to 50 "
                    + "characters, start with a letter "
                    + "and use only letters, numbers, "
                    + "dots, underscores or hyphens.";
        }

        // I check password length before hashing.
        if (password == null
                || password.length < 12
                || password.length > 1024) {

            return "Password must contain between "
                    + "12 and 1024 characters.";
        }

        // ========== PROCESSING ==========

        try {

            // I only register employees who already exist.
            if (!accountRepository.employeeExists(employeeId)) {

                return "Employee not found.";
            }

            // I prevent one employee from receiving
            // several authentication accounts.
            if (accountRepository.accountExistsForEmployee(
                    employeeId)) {

                return "Employee already has an account.";
            }

            // I prevent duplicate usernames.
            if (accountRepository.usernameExists(
                    validUsername)) {

                return "Username is already registered.";
            }

            // I convert the password into a secure hash.
            // I never pass the original password to SQLite.
            passwordHash = PasswordHasher.hashPassword(
                    password
            );

            // I save the employee, username and hash.
            rowsInserted = accountRepository.saveAccount(
                    employeeId,
                    validUsername,
                    passwordHash
            );

            // ========== OUTPUT ==========

            if (rowsInserted == 1) {

                return "Authentication account "
                        + "registered successfully!";
            }

            return "Account registration was not completed.";

        } catch (SQLException | IOException e) {

            // I do not print passwords or password hashes.
            // SQLite also enforces uniqueness if two
            // registration attempts happen at once.
            return "Account registration failed. "
                    + "Check employee and username details.";
        }
    }
}
