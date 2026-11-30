
package com.bankguard;

// ============================================================
// BANKGUARD v1.4 - PASSWORD HASHING TESTS
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use JUnit to automate password security testing.
import junit.framework.TestCase;

// I test my actual password hashing component.
import com.bankguard.security.PasswordHasher;

// I clear temporary passwords after testing.
import java.util.Arrays;

public class PasswordHasherTest extends TestCase {

    // ========================================================
    // 1. TESTING A VALID PASSWORD
    // ========================================================

    public void testCorrectPasswordIsAccepted() {

        // ========== DECLARATIONS ==========

        char[] password;
        String storedHash;

        // ========== INITIALISATION ==========

        password = "BankGuardPractice2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            storedHash = PasswordHasher.hashPassword(
                    password
            );

            // ========== VALIDATION ==========

            // I confirm the correct password is accepted.
            assertTrue(
                    PasswordHasher.verifyPassword(
                            password,
                            storedHash
                    )
            );

        } finally {

            // I clear the temporary password.
            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 2. TESTING AN INCORRECT PASSWORD
    // ========================================================

    public void testIncorrectPasswordIsRejected() {

        // ========== DECLARATIONS ==========

        char[] correctPassword;
        char[] incorrectPassword;

        String storedHash;

        // ========== INITIALISATION ==========

        correctPassword =
                "CorrectPractice2026!".toCharArray();

        incorrectPassword =
                "IncorrectPractice2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            storedHash = PasswordHasher.hashPassword(
                    correctPassword
            );

            // ========== VALIDATION ==========

            assertFalse(
                    PasswordHasher.verifyPassword(
                            incorrectPassword,
                            storedHash
                    )
            );

        } finally {

            Arrays.fill(correctPassword, '\0');
            Arrays.fill(incorrectPassword, '\0');
        }
    }

    // ========================================================
    // 3. TESTING RANDOM SALTS
    // ========================================================

    public void testSamePasswordCreatesDifferentHashes() {

        // ========== DECLARATIONS ==========

        char[] password;

        String firstHash;
        String secondHash;

        // ========== INITIALISATION ==========

        password = "BankGuardPractice2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            firstHash = PasswordHasher.hashPassword(
                    password
            );

            secondHash = PasswordHasher.hashPassword(
                    password
            );

            // ========== VALIDATION ==========

            // I check that random salts produce
            // different stored hashes.
            assertFalse(firstHash.equals(secondHash));

            // I confirm both hashes still verify correctly.
            assertTrue(
                    PasswordHasher.verifyPassword(
                            password,
                            firstHash
                    )
            );

            assertTrue(
                    PasswordHasher.verifyPassword(
                            password,
                            secondHash
                    )
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 4. TESTING SHORT PASSWORD REJECTION
    // ========================================================

    public void testShortPasswordIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;
        boolean rejected;

        // ========== INITIALISATION ==========

        password = "short".toCharArray();
        rejected = false;

        // ========== PROCESSING ==========

        try {

            try {

                PasswordHasher.hashPassword(password);

            } catch (IllegalArgumentException e) {

                rejected = true;
            }

            // ========== VALIDATION ==========

            assertTrue(
                    "Short passwords must be rejected.",
                    rejected
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // ========================================================
    // 5. TESTING INVALID STORED HASHES
    // ========================================================

    public void testCorruptedHashIsRejected() {

        // ========== DECLARATIONS ==========

        char[] password;

        // ========== INITIALISATION ==========

        password = "BankGuardPractice2026!".toCharArray();

        // ========== PROCESSING ==========

        try {

            // I reject invalid authentication data.
            assertFalse(
                    PasswordHasher.verifyPassword(
                            password,
                            "invalid-hash-format"
                    )
            );

            assertFalse(
                    PasswordHasher.verifyPassword(
                            password,
                            null
                    )
            );

            assertFalse(
                    PasswordHasher.verifyPassword(
                            password,
                            ""
                    )
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }
}

