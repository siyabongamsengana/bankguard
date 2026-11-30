
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURE PASSWORD HASHING
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use Java's built-in password hashing tools.
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// I generate random salts for every password.
import java.security.SecureRandom;
import java.security.MessageDigest;

// I encode binary values for database storage.
import java.util.Base64;
import java.util.Arrays;

// I handle cryptographic errors.
import java.security.GeneralSecurityException;

public final class PasswordHasher {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I use PBKDF2 to derive password hashes.
    private static final String ALGORITHM =
            "PBKDF2WithHmacSHA256";

    // I perform repeated hashing to slow password guessing.
    private static final int ITERATIONS = 600000;

    // I generate a different 16-byte salt for each password.
    private static final int SALT_LENGTH = 16;

    // I derive a 256-bit password hash.
    private static final int HASH_LENGTH_BITS = 256;

    private static final int HASH_LENGTH_BYTES = 32;

    // I require a reasonably long password.
    private static final int MIN_PASSWORD_LENGTH = 12;

    // I limit unusually large password inputs.
    private static final int MAX_PASSWORD_LENGTH = 1024;

    // I limit the iterations accepted from stored records
    // to prevent unexpectedly expensive verification.
    private static final int MAX_VERIFY_ITERATIONS = 1000000;

    // I generate cryptographically secure random values.
    private static final SecureRandom RANDOM =
            new SecureRandom();

    // I prevent this utility class from being instantiated.
    private PasswordHasher() {
    }

    // ========================================================
    // 2. HASHING A NEW PASSWORD
    // ========================================================

    public static String hashPassword(char[] password) {

        // ========== DECLARATIONS ==========

        byte[] salt;
        byte[] hash;

        String encodedSalt;
        String encodedHash;

        // ========== VALIDATION ==========

        // I require a password with sufficient length.
        if (password == null
                || password.length < MIN_PASSWORD_LENGTH
                || password.length > MAX_PASSWORD_LENGTH) {

            throw new IllegalArgumentException(
                    "Password must contain between 12 "
                    + "and 1024 characters."
            );
        }

        // ========== INITIALISATION ==========

        salt = new byte[SALT_LENGTH];

        // I create a new random salt for this password.
        RANDOM.nextBytes(salt);

        // ========== PROCESSING ==========

        // I derive the hash using the password and salt.
        hash = deriveHash(password, salt, ITERATIONS);

        // I encode the salt and hash as text for SQLite.
        encodedSalt = Base64.getEncoder()
                .encodeToString(salt);

        encodedHash = Base64.getEncoder()
                .encodeToString(hash);

        // I clear temporary binary values after use.
        Arrays.fill(salt, (byte) 0);
        Arrays.fill(hash, (byte) 0);

        // ========== OUTPUT ==========

        // I store the algorithm version, iteration count,
        // salt and hash together for future verification.
        return "pbkdf2_sha256"
                + "$" + ITERATIONS
                + "$" + encodedSalt
                + "$" + encodedHash;
    }

    // ========================================================
    // 3. VERIFYING AN EXISTING PASSWORD
    // ========================================================

    public static boolean verifyPassword(
            char[] password,
            String storedHash) {

        // ========== DECLARATIONS ==========

        String[] parts;

        int iterations;

        byte[] salt = null;
        byte[] expectedHash = null;
        byte[] actualHash = null;

        // ========== VALIDATION ==========

        // I reject missing passwords and hashes.
        if (password == null
                || password.length == 0
                || password.length > MAX_PASSWORD_LENGTH
                || storedHash == null
                || storedHash.length() > 256) {

            return false;
        }

        // ========== PROCESSING ==========

        try {

            // I separate the stored algorithm information.
            parts = storedHash.split("\\$", -1);

            // I require the format created by BankGuard.
            if (parts.length != 4) {

                return false;
            }

            if (!"pbkdf2_sha256".equals(parts[0])) {

                return false;
            }

            iterations = Integer.parseInt(parts[1]);

            // I reject unsupported iteration counts.
            if (iterations < ITERATIONS
                    || iterations > MAX_VERIFY_ITERATIONS) {

                return false;
            }

            // I decode the stored salt and expected hash.
            salt = Base64.getDecoder().decode(parts[2]);

            expectedHash =
                    Base64.getDecoder().decode(parts[3]);

            // I validate the expected binary lengths.
            if (salt.length != SALT_LENGTH
                    || expectedHash.length
                            != HASH_LENGTH_BYTES) {

                return false;
            }

            // I derive a new hash using the entered
            // password and the original salt.
            actualHash = deriveHash(
                    password,
                    salt,
                    iterations
            );

            // ========== OUTPUT ==========

            // I compare hashes without using String.equals.
            return MessageDigest.isEqual(
                    actualHash,
                    expectedHash
            );

        } catch (IllegalArgumentException e) {

            // I reject invalid or corrupted hash formats.
            return false;

        } finally {

            // I clear temporary binary values.
            if (salt != null) {
                Arrays.fill(salt, (byte) 0);
            }

            if (expectedHash != null) {
                Arrays.fill(expectedHash, (byte) 0);
            }

            if (actualHash != null) {
                Arrays.fill(actualHash, (byte) 0);
            }
        }
    }

    // ========================================================
    // 4. DERIVING MY PASSWORD HASH
    // ========================================================

    private static byte[] deriveHash(
            char[] password,
            byte[] salt,
            int iterations) {

        // ========== DECLARATIONS ==========

        PBEKeySpec specification = null;

        // ========== PROCESSING ==========

        try {

            // I describe how Java must derive the hash.
            specification = new PBEKeySpec(
                    password,
                    salt,
                    iterations,
                    HASH_LENGTH_BITS
            );

            // I create the PBKDF2 hashing engine.
            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(ALGORITHM);

            // ========== OUTPUT ==========

            return factory.generateSecret(
                    specification
            ).getEncoded();

        } catch (GeneralSecurityException e) {

            // I stop rather than store an insecure password.
            throw new IllegalStateException(
                    "Secure password hashing is unavailable.",
                    e
            );

        } finally {

            // I clear the password copy held by PBEKeySpec.
            if (specification != null) {
                specification.clearPassword();
            }
        }
    }
}
