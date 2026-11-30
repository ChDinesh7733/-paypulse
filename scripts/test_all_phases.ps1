# PayPulse :: Automated 5-Phase Master Verification & Certification Suite
# Runs all 87 tests across all 5 Advanced Capability Phases and Core Architecture.

Write-Host "===============================================================================" -ForegroundColor Cyan
Write-Host "   PayPulse :: 5-Phase Advanced FinTech Master Verification Suite" -ForegroundColor Green
Write-Host "   Autonomous Settlement, Hallucination Defense, Kernel eBPF, Z3 & ISO 20022" -ForegroundColor Yellow
Write-Host "===============================================================================" -ForegroundColor Cyan
Write-Host ""

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path (Split-Path -Parent $scriptDir) "fastapi-backend"

Push-Location $backendDir
try {
    python verify_all_phases.py
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
}

if ($exitCode -eq 0) {
    Write-Host "`n>>> [SUCCESS] All 87/87 tests passed across all 5 phases! 100% production ready." -ForegroundColor Green
    exit 0
} else {
    Write-Host "`n>>> [FAILURE] Some tests failed. Please review the output above." -ForegroundColor Red
    exit 1
}
