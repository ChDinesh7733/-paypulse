@echo off
title PayPulse Node.js Express Auth Server (Port 5000)
cd /d "%~dp0"
echo ==============================================================================
echo   PayPulse Institutional Node.js Express WebAuthn & JWT Engine
echo ==============================================================================
echo.

if not exist "node_modules\" (
    echo [INFO] Installing Node.js backend dependencies...
    call npm install
)

echo [INFO] Starting PayPulse Node.js Express Auth Server on http://localhost:5000...
call npx ts-node src/auth.ts
pause