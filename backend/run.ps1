# ExamGuard CBT - Spring Boot Launcher Script

Write-Host "==========================================================" -ForegroundColor Green
Write-Host " Starting ExamGuard CBT Platform (Spring Boot Edition)..." -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Green

$hasMvn = Get-Command mvn -ErrorAction SilentlyContinue

if ($hasMvn) {
    Write-Host "Using system Maven..." -ForegroundColor Yellow
    mvn spring-boot:run
} else {
    Write-Host "Maven not found in PATH." -ForegroundColor Yellow
    Write-Host "You can run this project using:" -ForegroundColor Cyan
    Write-Host "  1. Open this folder in IntelliJ IDEA / Eclipse / VS Code with Java Extension and run CbtApplication.java" -ForegroundColor White
    Write-Host "  2. Or install Apache Maven and run 'mvn spring-boot:run'" -ForegroundColor White
}
