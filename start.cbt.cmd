@echo off
setlocal EnableExtensions EnableDelayedExpansion

title ExamGuard CBT - Full Stack Launcher

set "ROOT_DIR=%~dp0"
set "BACKEND_POM=%ROOT_DIR%backend\pom.xml"

echo ==============================================================
echo   ExamGuard CBT - Starting Full Backend + Frontend
echo ==============================================================

:: Locate Maven (PATH first, then cached wrapper dists)
set "MVN_CMD="
where mvn >nul 2>&1
if %ERRORLEVEL%==0 (
    set "MVN_CMD=mvn"
) else (
    if exist "%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.6\bin\mvn.cmd" (
        set "MVN_CMD=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.6\bin\mvn.cmd"
    ) else (
        for /r "%USERPROFILE%\.m2\wrapper\dists" %%F in (mvn.cmd) do (
            if not defined MVN_CMD set "MVN_CMD=%%F"
        )
    )
)

if not defined MVN_CMD (
    echo [ERROR] Maven not found on PATH or in %USERPROFILE%\.m2\wrapper\dists.
    echo Please install Apache Maven or run CbtApplication.java from your IDE.
    pause
    exit /b 1
)

echo [INFO] Using Maven: %MVN_CMD%
echo [INFO] Serving frontend + API at: http://localhost:8080
echo.

:: If Node.js is installed and React dependencies exist, start Vite dev server too
where node >nul 2>&1
if %ERRORLEVEL%==0 (
    if exist "%ROOT_DIR%frontend-react\node_modules" (
        echo [INFO] Starting React dev server on http://localhost:5173 ...
        start "ExamGuard CBT React" /D "%ROOT_DIR%frontend-react" npm run dev
    ) else (
        echo [INFO] React frontend found in frontend-react\ ^(run "npm install" there to enable Vite on :5173^).
    )
)

:: Open default browser after server has a moment to boot
start "" powershell -NoProfile -WindowStyle Hidden -Command "Start-Sleep -Seconds 8; Start-Process 'http://localhost:8080'"

echo [INFO] Starting Spring Boot backend... (Press Ctrl+C to stop)
echo.
call "%MVN_CMD%" -f "%BACKEND_POM%" spring-boot:run

endlocal
