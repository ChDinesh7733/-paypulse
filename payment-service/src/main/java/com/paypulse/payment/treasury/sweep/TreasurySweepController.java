package com.paypulse.payment.treasury.sweep;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/treasury/sweep")
@CrossOrigin(origins = "*")
public class TreasurySweepController {

    private final TreasuryLiquiditySweepService sweepService;

    public TreasurySweepController(TreasuryLiquiditySweepService sweepService) {
        this.sweepService = sweepService;
    }

    @GetMapping("/snapshot")
    public ResponseEntity<TreasuryPortfolioSnapshot> getSnapshot() {
        return ResponseEntity.ok(sweepService.getSnapshot());
    }

    @PostMapping("/execute")
    public ResponseEntity<SweepExecutionResult> executeSweep(@RequestBody SweepExecutionRequest request) {
        SweepExecutionResult result = sweepService.executeSweep(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/auto-sweep-eod")
    public ResponseEntity<List<SweepExecutionResult>> executeAutoSweep() {
        List<SweepExecutionResult> results = sweepService.executeAutomatedEodSweep();
        return ResponseEntity.ok(results);
    }

    @PostMapping("/emergency-recall")
    public ResponseEntity<SweepExecutionResult> emergencyRecall(@RequestBody(required = false) Map<String, BigDecimal> payload) {
        BigDecimal surgeAmount = payload != null ? payload.get("surgeAmount") : null;
        SweepExecutionResult result = sweepService.simulateEmergencySettlementSurgeAndRecall(surgeAmount);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/history")
    public ResponseEntity<List<SweepExecutionResult>> getHistory() {
        return ResponseEntity.ok(sweepService.getHistory());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetPortfolio() {
        sweepService.resetToBaseline();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Treasury portfolio reset to baseline ($50M capital)"));
    }
}
