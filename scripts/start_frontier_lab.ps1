# ==============================================================================
# PayPulse Frontier Lab :: Microservices Launcher & Orchestrator
# ==============================================================================
# Quizzes candidates or launches all 11 research microservices:
#   Stage 1: SMT/Z3 Settlement Guard                  (Port 8094)
#   Stage 2: Residual Trust Ledger (PBFT)             (Port 8095)
#   Stage 3: KYA Mandate Provenance                   (Port 8096)
#   Stage 4: Streaming Graph Fraud Ring               (Port 8097)
#   Stage 5: TLA+ Hold Lifecycle                      (Port 8098)
#   Stage 6: Post-Quantum Crypto Agility              (Port 8099)
#   Stage 7: FlowScore Credit Underwriting            (Port 8100)
#   Stage 8: System Connector Engine (SCE) & CLIP     (Port 8101)
#   Stage 9: Recursive STARK & PQC Aggregator         (Port 8102)
#   Stage 10: Agentic Payment Gate & 5-Layer Plane    (Port 8103)
#   Stage 11: Institutional Mesh (DID/MPC/Regulatory) (Port 8104)
# ==============================================================================

param(
    [string]$Action = "interactive"
)

$Host.UI.RawUI.WindowTitle = "PayPulse Frontier Lab :: Orchestration Control"
$RootPath = Split-Path -Parent $PSScriptRoot
Set-Location $RootPath

function Write-Banner {
    Clear-Host
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host "  PAYPULSE FRONTIER LAB :: 11 RESEARCH ENGINES ORCHESTRATION" -ForegroundColor Cyan
    Write-Host "  Target: Stripe, Razorpay, JPMC, Goldman Sachs, AWS, Morgan Stanley" -ForegroundColor Yellow
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host ""
}

$modules = @{
    1 = @{ name = "frontier-settlement-guard"; port = 8094; desc = "SMT/Z3 Settlement Guard" }
    2 = @{ name = "frontier-residual-trust-ledger"; port = 8095; desc = "Residual Trust Ledger (PBFT)" }
    3 = @{ name = "frontier-kya-mandate"; port = 8096; desc = "KYA Mandate Provenance" }
    4 = @{ name = "frontier-graph-fraud"; port = 8097; desc = "Streaming Graph Fraud Ring" }
    5 = @{ name = "frontier-tla-hold"; port = 8098; desc = "Machine-Checked TLA+ Hold Lifecycle" }
    6 = @{ name = "frontier-pqc-agility"; port = 8099; desc = "Post-Quantum Crypto Agility" }
    7 = @{ name = "frontier-flowscore"; port = 8100; desc = "FlowScore Credit Underwriting" }
    8 = @{ name = "frontier-sce-engine"; port = 8101; desc = "System Connector Engine (SCE) & CLIP" }
    9 = @{ name = "frontier-recursive-stark"; port = 8102; desc = "Recursive STARK & PQC Aggregator" }
    10 = @{ name = "frontier-agentic-gate"; port = 8103; desc = "Agentic Payment Gate & 5-Layer Plane" }
    11 = @{ name = "frontier-institutional-mesh"; port = 8104; desc = "Institutional Mesh (DID/MPC/Regulatory)" }
}

function Test-PortStatus($port) {
    $tcp = New-Object Net.Sockets.TcpClient
    try {
        $async = $tcp.BeginConnect("127.0.0.1", $port, $null, $null)
        $wait = $async.AsyncWaitHandle.WaitOne(200, $false)
        if ($wait) {
            $tcp.EndConnect($async)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $tcp.Close()
    }
}

function Start-FrontierService($stageNum) {
    $m = $modules[$stageNum]
    if ($null -eq $m) {
        Write-Host "Invalid stage number: $stageNum" -ForegroundColor Red
        return
    }
    
    $online = Test-PortStatus $m.port
    if ($online) {
        Write-Host "[$($m.port)] $($m.desc) is ALREADY RUNNING!" -ForegroundColor Green
        return
    }
    
    Write-Host "Launching Stage $stageNum ($($m.desc)) on Port $($m.port)..." -ForegroundColor White
    $cmd = "cd '$RootPath\paypulse-research-layer\$($m.name)'; ..\..\mvnw.cmd spring-boot:run"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", $cmd
}

function Show-HealthStatus {
    Write-Host ""
    Write-Host "Current Health Status across Ports 8094-8104:" -ForegroundColor Cyan
    Write-Host "------------------------------------------------------------------------------" -ForegroundColor DarkGray
    foreach ($k in $modules.Keys | Sort-Object) {
        $m = $modules[$k]
        $online = Test-PortStatus $m.port
        if ($online) {
            Write-Host "  Stage $k : Port $($m.port) [ONLINE]  -> $($m.desc)" -ForegroundColor Green
        } else {
            Write-Host "  Stage $k : Port $($m.port) [OFFLINE] -> $($m.desc)" -ForegroundColor DarkGray
        }
    }
    Write-Host ""
}

# Interactive Menu
do {
    Write-Banner
    Show-HealthStatus
    
    Write-Host "Available Options:" -ForegroundColor White
    Write-Host "  [1] Launch All 11 Frontier Microservices Concurrently (Ports 8094-8104)" -ForegroundColor Yellow
    Write-Host "  [2] Launch a Single Microservice (Stage 1 to 11)" -ForegroundColor White
    Write-Host "  [3] Run Automated 11-Module Concurrent Test Suite (113/113 Tests)" -ForegroundColor White
    Write-Host "  [4] Run Interactive Live HTTP Demo Script (11 Stages)" -ForegroundColor White
    Write-Host "  [5] Run Interactive Mock Interview Viva Examiner (31 Qs)" -ForegroundColor White
    Write-Host "  [6] Refresh Status" -ForegroundColor Gray
    Write-Host "  [0] Exit" -ForegroundColor Red
    Write-Host ""
    
    $choice = Read-Host "Select an option [0-6]"
    
    switch ($choice) {
        "1" {
            Write-Host "Launching all 11 Frontier engines in separate background windows..." -ForegroundColor Cyan
            foreach ($k in $modules.Keys | Sort-Object) {
                Start-FrontierService $k
                Start-Sleep -Milliseconds 600
            }
            Write-Host "All 11 microservices launched! Waiting 5s before refreshing..." -ForegroundColor Green
            Start-Sleep -Seconds 5
        }
        "2" {
            $st = Read-Host "Enter Stage Number to launch [1-11]"
            if ($st -match "^([1-9]|1[0-1])$") {
                Start-FrontierService ([int]$st)
                Start-Sleep -Seconds 2
            } else {
                Write-Host "Invalid selection. Please choose 1-11." -ForegroundColor Red
                Start-Sleep -Seconds 1
            }
        }
        "3" {
            Write-Host "Executing Master Concurrent Maven Test Suite..." -ForegroundColor Cyan
            & "$RootPath\paypulse-research-layer\test_all_frontier_stages.ps1"
            Read-Host "Press Enter to return to menu..."
        }
        "4" {
            & "$RootPath\scripts\demo_frontier_lab.ps1"
            Read-Host "Press Enter to return to menu..."
        }
        "5" {
            & "$RootPath\scripts\mock_interview_examiner.ps1"
            Read-Host "Press Enter to return to menu..."
        }
        "6" {
            # Loop will refresh
        }
        "0" {
            Write-Host "Exiting. Happy Interviewing!" -ForegroundColor Green
            break
        }
        default {
            Write-Host "Invalid choice, please select 0-6." -ForegroundColor Red
            Start-Sleep -Seconds 1
        }
    }
} while ($choice -ne "0")
