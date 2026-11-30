
package com.bankguard.security;

// ============================================================
// BANKGUARD v1.4 - SECURE AUTHENTICATED SESSION MANAGER
// ============================================================

// ============================================================
// IMPORTS
// ============================================================

// I use my login service to verify employee credentials.
import com.bankguard.service.LoginService;

// I use my database to detect revoked sessions.
import java.sql.SQLException;

// I track when sessions start and expire.
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// I create unpredictable session identifiers.
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Arrays;

public final class SessionManager {

    // ========================================================
    // 1. DECLARATIONS
    // ========================================================

    // I allow a maximum of 30 minutes without activity.
    private static final Duration IDLE_TIMEOUT =
            Duration.ofMinutes(30);

    // I limit the total login session to 8 hours.
    private static final Duration MAX_SESSION_LIFETIME =
            Duration.ofHours(8);

    // I use secure randomness for session identifiers.
    private final SecureRandom random;
    private final Clock clock;

    // I verify usernames and passwords through
    // the existing BankGuard login service.
    private final LoginService loginService;

    // I check whether an administrator has revoked
    // an employee's earlier login sessions.
    private final AccountSessionVersionRepository
            sessionVersionRepository;

    // I maintain one active employee session
    // for this local BankGuard console instance.
    private Session activeSession;

    // ========================================================
    // 2. REPRESENTING A VERIFIED EMPLOYEE
    // ========================================================

    // I expose the authenticated employee identity
    // without exposing the internal session token.
    public record Identity(
            int accountId,
            int employeeId,
            String username
    ) {
    }

    // ========================================================
    // 3. STORING INTERNAL SESSION INFORMATION
    // ========================================================

    private static final class Session {

        // I keep the token private to this class.
        private final String token;

        // I store the verified employee.
        private final Identity identity;

        // I remember when the session began.
        private final Instant createdAt;

        // I record the database version at login.
        private final long sessionVersion;

        // I track the most recent valid activity.
        private Instant lastActivity;

        private Session(
                String token,
                Identity identity,
                Instant createdAt,
                long sessionVersion) {

            this.token = token;

            this.identity = identity;

            this.createdAt = createdAt;

            this.lastActivity = createdAt;

            this.sessionVersion = sessionVersion;
        }
    }

    // ========================================================
    // 4. INITIALISATION
    // ========================================================

    public SessionManager() {
        this(Clock.systemUTC());
    }

    SessionManager(Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock);

        // ========== INITIALISATION ==========

        // I prepare the secure random generator.
        random = new SecureRandom();

        // I reuse the existing login and lockout rules.
        loginService = new LoginService();

        // I prepare the database revocation checker.
        sessionVersionRepository =
                new AccountSessionVersionRepository();

        // I start BankGuard without a signed-in employee.
        activeSession = null;
    }

    // ========================================================
    // 5. SIGNING IN AN EMPLOYEE
    // ========================================================

    public synchronized boolean login(
            String username,
            char[] password) {

        // ========== DECLARATIONS ==========

        LoginService.LoginResult result;

        Identity identity;

        byte[] tokenBytes;

        String token;

        Instant now;

        long sessionVersion;

        // ========== INITIALISATION ==========

        // I end any previous session before login.
        activeSession = null;

        // ========== VALIDATION ==========

        // I reject missing credentials before
        // asking the login service to verify them.
        if (username == null
                || username.isBlank()
                || password == null
                || password.length == 0) {

            return false;
        }

        // ========== PROCESSING ==========

        // I verify the supplied credentials using
        // the existing authentication and lockout rules.
        result = loginService.verifyLogin(
                username,
                password
        );

        // ========== VALIDATION ==========

        if (result == null || !result.successful()) {

            return false;
        }

        // I only use identities returned by
        // successful credential verification.
        if (result.accountId() <= 0
                || result.employeeId() <= 0
                || result.username() == null) {

            return false;
        }

        // ========== PROCESSING ==========

        identity = new Identity(
                result.accountId(),
                result.employeeId(),
                result.username()
        );

        // I read the current account session version.
        //
        // If the account was disabled between password
        // verification and this check, login is rejected.
        try {

            sessionVersion = sessionVersionRepository.getVersion(
                    identity.accountId()
            );

        } catch (SQLException | SecurityException e) {

            // I reject login when I cannot verify
            // the account's active state and version.
            return false;
        }

        // ========== SESSION TOKEN ==========

        // I generate 32 random bytes.
        tokenBytes = new byte[32];

        random.nextBytes(tokenBytes);

        // I encode the session identifier.
        token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        // I clear the temporary random byte array.
        Arrays.fill(tokenBytes, (byte) 0);

        // ========== INITIALISATION ==========

        now = clock.instant();

        // I bind the session to the current database
        // version so later changes can invalidate it.
        activeSession = new Session(
                token,
                identity,
                now,
                sessionVersion
        );

        // ========== OUTPUT ==========

        return true;
    }

    // ========================================================
    // 6. READING THE AUTHENTICATED EMPLOYEE
    // ========================================================

    public synchronized Identity currentIdentity() {

        // ========== VALIDATION ==========

        // I reject requests without an active session.
        if (activeSession == null) {

            return null;
        }

        // I expire inactive or excessively old sessions.
        if (hasExpired(activeSession)) {

            activeSession = null;

            return null;
        }

        // I also verify that the employee's account
        // has not been disabled or its session revoked.
        if (!sessionVersionRepository.isVersionCurrent(
                activeSession.identity.accountId(),
                activeSession.sessionVersion)) {

            // I immediately remove the invalid session.
            activeSession = null;

            return null;
        }

        // ========== PROCESSING ==========

        // I update the activity time only after
        // completing all session security checks.
        activeSession.lastActivity = clock.instant();

        // ========== OUTPUT ==========

        return activeSession.identity;
    }

    // ========================================================
    // 7. CHECKING SESSION VALIDITY
    // ========================================================

    public synchronized boolean isAuthenticated() {

        // ========== OUTPUT ==========

        // I do not trust only the existence of
        // a session object.
        //
        // I recheck expiry and database revocation.
        return currentIdentity() != null;
    }

    // ========================================================
    // 8. LOGGING OUT
    // ========================================================

    public synchronized void logout() {

        // ========== PROCESSING ==========

        // I remove the active session immediately.
        activeSession = null;
    }

    // ========================================================
    // 9. CHECKING SESSION EXPIRY
    // ========================================================

    private boolean hasExpired(Session session) {

        // ========== DECLARATIONS ==========

        Instant now;

        Duration idleTime;

        Duration totalTime;

        // ========== INITIALISATION ==========

        now = clock.instant();

        // I calculate the time since the last activity.
        idleTime = Duration.between(
                session.lastActivity,
                now
        );

        // I calculate the full age of the session.
        totalTime = Duration.between(
                session.createdAt,
                now
        );

        // ========== OUTPUT ==========

        return idleTime.compareTo(IDLE_TIMEOUT) >= 0
                || totalTime.compareTo(MAX_SESSION_LIFETIME) >= 0;
    }
}
