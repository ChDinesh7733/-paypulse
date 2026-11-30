# PayPulse :: Distributed FinTech Engine PowerShell Launcher
Write-Host "===============================================================================" -ForegroundColor Cyan
Write-Host "  PayPulse :: Distributed FinTech Payment & Settlement Engine" -ForegroundColor Green
Write-Host "  Target: JP Morgan Chase, Stripe, Razorpay, Google, Visa" -ForegroundColor Yellow
Write-Host "===============================================================================" -ForegroundColor Cyan

$RootPath = Split-Path -Parent $PSScriptRoot
Set-Location $RootPath

# Check Java
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Host "[ERROR] Java 17+ is required but not found in PATH." -ForegroundColor Red
    exit 1
}

# Check Python
if (-not (Get-Command python -ErrorAction SilentlyContinue)) {
    Write-Host "[ERROR] Python 3 is required but not found in PATH." -ForegroundColor Red
    exit 1
}

# Check Node
if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    Write-Host "[ERROR] Node.js is required but not found in PATH." -ForegroundColor Red
    exit 1
}

Write-Host "[1/4] Launching Spring Cloud API Gateway on Port 8080..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootPath'; java -jar api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar"

Write-Host "[2/4] Launching Python ML Fraud Radar on Port 8091..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootPath\ml-fraud-detector'; python main.py"

Write-Host "[3/4] Launching Post-Quantum Batch Service on Port 8090..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootPath\paypulse-research-layer\batch-pq-service'; ..\..\mvnw.cmd spring-boot:run"

Write-Host "[4/4] Launching React 18 FinTech Frontend on Port 3000..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootPath\paypulse-ui'; npm run dev -- --port 3000"

Write-Host ""
Write-Host "===============================================================================" -ForegroundColor Cyan
Write-Host " [SUCCESS] PayPulse Engine is now running!" -ForegroundColor Green
Write-Host "  - React 18 UI Dashboard:      http://localhost:3000" -ForegroundColor Yellow
Write-Host "  - API Gateway Proxy:          http://localhost:8080" -ForegroundColor Yellow
Write-Host "  - Python ML Fraud Radar:      http://localhost:8091/health" -ForegroundColor Yellow
Write-Host "  - Post-Quantum Batch Service: http://localhost:8090/actuator/health" -ForegroundColor Yellow
Write-Host "  - Actuator Health Check:      http://localhost:8080/actuator/health" -ForegroundColor Yellow
Write-Host "===============================================================================" -ForegroundColor Cyan
