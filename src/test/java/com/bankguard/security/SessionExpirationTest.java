package com.bankguard.security;

import com.bankguard.database.DatabaseManager;
import com.bankguard.web.WebAccountProvisioning;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class SessionExpirationTest {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();
    private final String original = System.getProperty("bankguard.db.url");
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final String PASSWORD = "Example-Local-Session-Password";

    @Before public void prepareDatabase() throws Exception {
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + directory.newFile("sessions.db"));
        assertTrue(new DatabaseManager().createTables());
        SecuritySetup.initialiseRoles();
        WebAccountProvisioning.firstAdministrator("Session Test", "session-test", PASSWORD.toCharArray());
    }

    @After public void restoreDatabase() {
        if (original == null) System.clearProperty("bankguard.db.url");
        else System.setProperty("bankguard.db.url", original);
    }

    @Test public void inactiveSessionExpiresAtThirtyMinutes() {
        var clock = new TestClock();
        var session = new SessionManager(clock);
        assertTrue(session.login("session-test", PASSWORD.toCharArray()));
        clock.advance(Duration.ofMinutes(30));
        assertNull(session.currentIdentity());
    }

    @Test public void activeSessionExpiresAtEightHours() {
        var clock = new TestClock();
        var session = new SessionManager(clock);
        assertTrue(session.login("session-test", PASSWORD.toCharArray()));
        for (int step = 0; step < 23; step++) {
            clock.advance(Duration.ofMinutes(20));
            assertNotNull(session.currentIdentity());
        }
        clock.advance(Duration.ofMinutes(20));
        assertNull(session.currentIdentity());
    }

    private static final class TestClock extends Clock {
        private Instant time = START;

        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return Clock.fixed(time, zone); }
        @Override public Instant instant() { return time; }
        void advance(Duration elapsed) { time = time.plus(elapsed); }
    }
}
