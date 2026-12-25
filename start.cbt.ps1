# ExamGuard CBT - One-Command Full-Stack Launcher (Backend + Frontend)
$ErrorActionPreference = "Stop"

$RootDir    = Split-Path -Parent $MyInvocation.MyCommand.Path
$BackendPom = Join-Path $RootDir "backend\pom.xml"

Write-Host "==============================================================" -ForegroundColor Cyan
Write-Host "  ExamGuard CBT - Starting Full Backend + Frontend" -ForegroundColor Green
Write-Host "==============================================================" -ForegroundColor Cyan

# Locate Maven (PATH first, then cached Maven wrapper distributions)
$MvnCmd = (Get-Command mvn -ErrorAction SilentlyContinue).Source
if (-not $MvnCmd) {
    $DefaultMvn = Join-Path $env:USERPROFILE ".m2\wrapper\dists\apache-maven-3.9.6\bin\mvn.cmd"
    if (Test-Path $DefaultMvn) {
        $MvnCmd = $DefaultMvn
    } else {
        $Found = Get-ChildItem -Recurse (Join-Path $env:USERPROFILE ".m2\wrapper\dists") -Filter "mvn.cmd" -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($Found) { $MvnCmd = $Found.FullName }
    }
}

if (-not $MvnCmd) {
    Write-Host "[ERROR] Maven not found on PATH or in .m2\wrapper\dists." -ForegroundColor Red
    Write-Host "Install Apache Maven or run CbtApplication.java from your IDE." -ForegroundColor Yellow
    exit 1
}

Write-Host "[INFO] Using Maven: $MvnCmd" -ForegroundColor Yellow
Write-Host "[INFO] Serving frontend + API at: http://localhost:8080" -ForegroundColor Green

# Optional: start React Vite dev server if Node.js + node_modules exist
$HasNode = Get-Command node -ErrorAction SilentlyContinue
$ReactDir = Join-Path $RootDir "frontend-react"
if ($HasNode -and (Test-Path (Join-Path $ReactDir "node_modules"))) {
    Write-Host "[INFO] Starting React dev server at: http://localhost:5173" -ForegroundColor Green
    Start-Process -FilePath "npm" -ArgumentList "run", "dev" -WorkingDirectory $ReactDir
}

# Open browser after a short delay
Start-Job -ScriptBlock {
    Start-Sleep -Seconds 8
    Start-Process "http://localhost:8080"
} | Out-Null

Write-Host "[INFO] Booting Spring Boot server... (Press Ctrl+C to stop)" -ForegroundColor Cyan
& $MvnCmd -f $BackendPom spring-boot:run
