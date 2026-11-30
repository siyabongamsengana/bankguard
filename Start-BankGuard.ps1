$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
        throw 'Install Java 17 and add its bin folder to PATH.'
    }
    if (-not (Test-Path 'target/classes/com/bankguard/web/WebApp.class') -or
        -not (Get-ChildItem 'target/dependency/sqlite-jdbc-*.jar' -ErrorAction SilentlyContinue)) {
        if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
            throw 'Install Apache Maven and add its bin folder to PATH before the first launch.'
        }
        & mvn compile org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies '-DincludeScope=runtime'
        if ($LASTEXITCODE -ne 0) { throw 'BankGuard build failed.' }
    }
    & java -cp 'target/classes;target/dependency/*' com.bankguard.web.WebApp
    if ($LASTEXITCODE -ne 0) { throw 'BankGuard could not start.' }
} finally {
    Pop-Location
}
