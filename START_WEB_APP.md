# Start BankGuard locally

Install Java 17 and Maven. In the repository root, run:

```sh
mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies -DincludeScope=runtime
java -cp "target/classes:target/dependency/*" com.bankguard.web.WebApp
```

In Windows PowerShell, use a semicolon in the quoted classpath:

```powershell
java -cp "target/classes;target/dependency/*" com.bankguard.web.WebApp
```

Open <http://127.0.0.1:8080>. On a fresh database, create the first administrator
in the browser, then sign in and use **People & access** to create separate staff
accounts. The administrator can create personal learning projects. Assign
bank-wide GRC roles explicitly to the employees who need them.

Startup upgrades the SQLite database automatically. Back up an existing
database before upgrading. To work on a copy, add
`-Dbankguard.db.url=jdbc:sqlite:/absolute/path/to/copy.db` before `-cp` in the
Java command. The default database is `bankguard.db` in the working directory.

The server binds to the loopback interface. Stop it with Ctrl+C.

## Tests

Run `mvn clean test` for the Java and HTTP tests. For the Chromium acceptance
test, compile the application and copy runtime dependencies as shown above.
With Node.js 18 or newer, run:

```sh
npm --prefix browser-tests ci
cd browser-tests
npx playwright install chromium
npm test
```

The acceptance test starts its own server on port 8080 and uses a temporary
database. Stop any other BankGuard server first. Set `BANKGUARD_CHROMIUM` to
use an installed Chromium binary instead of Playwright's downloaded browser.
