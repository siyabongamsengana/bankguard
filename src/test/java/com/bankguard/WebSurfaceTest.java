package com.bankguard;

import com.bankguard.web.LocalWebServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.Test;
import static org.junit.Assert.*;

/** HTTP routes backed by an isolated SQLite database. */
public class WebSurfaceTest {
    private final String original = System.getProperty("bankguard.db.url");

    @org.junit.Rule public final org.junit.rules.TemporaryFolder temp = new org.junit.rules.TemporaryFolder();

    @org.junit.Before public void initialiseDatabase() throws Exception {
        System.setProperty("bankguard.db.url", "jdbc:sqlite:" + temp.newFile("web.db"));
        assertTrue(new com.bankguard.database.DatabaseManager().createTables());
        com.bankguard.security.SecuritySetup.initialiseRoles();
        com.bankguard.web.WebAccountProvisioning.firstAdministrator("Web Test", "web-test",
                "Example-Local-Web-Password".toCharArray());
    }

    @org.junit.After public void restoreDatabaseProperty() {
        if (original == null) System.clearProperty("bankguard.db.url");
        else System.setProperty("bankguard.db.url", original);
    }

    @Test public void loginAndAssetsAreServedLocally() throws Exception {
        LocalWebServer server = new LocalWebServer(new InetSocketAddress("127.0.0.1",0));
        server.start();
        try {
            HttpClient http=HttpClient.newHttpClient();
            String base="http://127.0.0.1:"+server.port();
            HttpResponse<String> login=http.send(HttpRequest.newBuilder(URI.create(base+"/login")).GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,login.statusCode());
            assertTrue(login.body().contains("BankGuard"));
            assertTrue(login.body().contains("/assets/app.css"));
            assertTrue(login.headers().firstValue("Content-Security-Policy").orElse("").contains("script-src 'self'"));
            assertEquals(200,http.send(HttpRequest.newBuilder(URI.create(base+"/assets/app.css")).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(200,http.send(HttpRequest.newBuilder(URI.create(base+"/assets/app.js")).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(200,http.send(HttpRequest.newBuilder(URI.create(base+"/assets/shield.png")).GET().build(),HttpResponse.BodyHandlers.ofByteArray()).statusCode());
        } finally {server.stop();}
    }
    @Test public void unauthenticatedWorkspacesAreNotPublic() throws Exception {
        LocalWebServer server = new LocalWebServer(new InetSocketAddress("127.0.0.1",0));
        server.start();
        try {
            HttpClient http=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
            String base="http://127.0.0.1:"+server.port();
            HttpResponse<String> page=http.send(HttpRequest.newBuilder(URI.create(base+"/workspace/risks")).GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(303,page.statusCode());
            assertEquals("/login",page.headers().firstValue("Location").orElse(""));
            HttpResponse<String> mutation=http.send(HttpRequest.newBuilder(URI.create(base+"/actions/risk")).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString("title=No" )).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(401,mutation.statusCode());
        } finally {server.stop();}
    }
}
