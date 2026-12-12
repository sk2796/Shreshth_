<#
.SYNOPSIS
Builds the Shreshth Agro ERP Windows Desktop Installer (.exe) using jpackage.
Bundles the React frontend inside the Spring Boot JAR, a trimmed Java 25 runtime,
and optional portable PostgreSQL binaries (place Windows x64 pgsql\ next to this script).
#>
param(
    [string]$Version = "1.0.0",
    [string]$PostgresBinDir = ".\pgsql"
)

$ErrorActionPreference = "Stop"

Write-Host "1. Building React frontend..." -ForegroundColor Cyan
Push-Location frontend
npm ci
npm run build
Pop-Location

Write-Host "2. Copying frontend/dist into backend static resources..." -ForegroundColor Cyan
$staticDir = "backend\src\main\resources\static"
if (Test-Path $staticDir) { Remove-Item $staticDir -Recurse -Force }
New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
Copy-Item "frontend\dist\*" $staticDir -Recurse -Force

Write-Host "3. Building Spring Boot executable JAR..." -ForegroundColor Cyan
Push-Location backend
.\mvnw.cmd clean package -DskipTests
Pop-Location

$jarFile = Get-ChildItem "backend\target\shreshth-erp-*.jar" | Where-Object { $_.Name -notlike "*.original" } | Select-Object -First 1
if (-not $jarFile) { throw "Executable JAR not found in backend\target" }

$distInput = "dist\input"
$distOut = "dist\installer"
if (Test-Path "dist") { Remove-Item "dist" -Recurse -Force }
New-Item -ItemType Directory -Path $distInput -Force | Out-Null
New-Item -ItemType Directory -Path $distOut -Force | Out-Null
Copy-Item $jarFile.FullName $distInput

$jpackageArgs = @(
    "--type", "exe",
    "--name", "Shreshth Agro ERP",
    "--app-version", $Version,
    "--vendor", "Shreshth Agro Mills",
    "--input", $distInput,
    "--main-jar", $jarFile.Name,
    "--dest", $distOut,
    "--win-dir-chooser",
    "--win-shortcut",
    "--win-menu",
    "--java-options", "-Dapp.platform.desktop-mode=true",
    "--java-options", "-Dshreshth.desktop.embedded-pg=true",
    "--java-options", "-Dshreshth.desktop.pg-port=5433",
    "--java-options", "-Dspring.datasource.url=jdbc:postgresql://localhost:5433/postgres"
)

if (Test-Path $PostgresBinDir) {
    Write-Host "4. Bundling portable PostgreSQL from $PostgresBinDir..." -ForegroundColor Cyan
    $jpackageArgs += @("--app-content", $PostgresBinDir)
} else {
    Write-Warning "Portable PostgreSQL folder ($PostgresBinDir) not found; installer will expect local or cloud PostgreSQL."
}

Write-Host "5. Running jpackage..." -ForegroundColor Cyan
& jpackage @jpackageArgs

Write-Host "Done! Installer generated in $distOut" -ForegroundColor Green
