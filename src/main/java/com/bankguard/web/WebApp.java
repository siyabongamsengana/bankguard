package com.bankguard.web;

import com.bankguard.database.DatabaseManager;
import com.bankguard.security.SecuritySetup;
import java.net.InetSocketAddress;
import java.sql.SQLException;

/** A local browser interface for the existing BankGuard SQLite application. */
public final class WebApp {
    private WebApp() { }

    public static void main(String[] args) throws Exception {
        // I do not expose this application to the internet.
        if (args.length != 0) {
            System.err.println("Usage: WebApp (no arguments)");
            return;
        }
        if (!new DatabaseManager().createTables()) {
            throw new SQLException("BankGuard database setup failed.");
        }
        SecuritySetup.initialiseRoles();
        LocalWebServer server = new LocalWebServer(new InetSocketAddress("127.0.0.1", 8080));
        server.start();
        System.out.println("BankGuard Web is running at http://127.0.0.1:8080");
        System.out.println("Only this computer can connect. Press Ctrl+C to stop.");
    }
}
