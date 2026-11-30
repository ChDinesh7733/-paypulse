@echo off
title PayPulse :: Distributed FinTech Engine Launcher
color 0A

echo ===============================================================================
echo     ____              ____        __           ______ _       ______          __  
echo    / __ \____ ___  __/ __ \__  __/ /_______   / ____/(_)___  /_  __/__  _____/ /_ 
echo   / /_/ / __ `/ / / / /_/ / / / / / ___/ _ \ / /_   / / __ \  / / / _ \/ ___/ __ \
echo  / ____/ /_/ / /_/ / ____/ /_/ / (__  )  __// __/  / / / / / / / /  __/ /__/ / / /
echo /_/    \__,_/\__, /_/    \__,_/_/____/\___//_/    /_/_/ /_/ /_/  \___/\___/_/ /_/ 
echo             /____/                                                                
echo ===============================================================================
echo [INFO] Distributed FinTech Payment ^& Settlement Engine
echo [INFO] Target Audience: JP Morgan Chase, Stripe, Razorpay, Google, Visa
echo ===============================================================================

cd /d "%~dp0\.."

echo [1/4] Checking Prerequisites (Java 17+, Python 3, Node.js)...
where java >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Java 17+ not found in PATH!
    pause
    exit /b 1
)

where python >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Python 3 not found in PATH!
    pause
    exit /b 1
)

where node >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Node.js not found in PATH!
    pause
    exit /b 1
)

echo [2/4] Starting Spring Cloud API Gateway (:8080)...
start "PayPulse API Gateway (:8080)" cmd /k "java -jar api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar"

echo [3/4] Starting Python ML Fraud Radar (:8091)...
start "PayPulse ML Fraud Detector (:8091)" cmd /k "cd ml-fraud-detector && python main.py"

echo [4/4] Starting React 18 FinTech Frontend (:3000)...
start "PayPulse React UI (:3000)" cmd /k "cd paypulse-ui && npm run dev -- --port 3000"

echo ===============================================================================
echo [SUCCESS] PayPulse Full Platform Launched!
echo.
echo   - React 18 UI Dashboard:      http://localhost:3000
echo   - API Gateway Proxy:          http://localhost:8080
echo   - Python ML Fraud Radar:      http://localhost:8091/health
echo   - Post-Quantum Batch Service: http://localhost:8090/actuator/health
echo   - Gateway Health Check:       http://localhost:8080/actuator/health
echo ===============================================================================
pause
