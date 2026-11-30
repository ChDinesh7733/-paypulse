package com.paypulse.payment.sovereign;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for Autonomous Multi-Agent AI Liquidity Sovereign & Central Bank Macro-Stabilization Engine.
 */
@RestController
@RequestMapping("/api/v1/sovereign")
@CrossOrigin(origins = "*")
public class SovereignMacroStabilizationController {

    private final SovereignMacroStabilizationService sovereignService;

    public SovereignMacroStabilizationController(SovereignMacroStabilizationService sovereignService) {
        this.sovereignService = sovereignService;
    }

    @GetMapping("/metrics")
    public ResponseEntity<SovereignMacroMetrics> getMetrics() {
        return ResponseEntity.ok(sovereignService.getMacroMetrics());
    }

    @GetMapping("/taylor-rule")
    public ResponseEntity<TaylorRuleCalculationResult> getTaylorRule() {
        return ResponseEntity.ok(sovereignService.computeTaylorRule());
    }

    @GetMapping("/banks")
    public ResponseEntity<List<InterbankMemberBankRecord>> getMemberBanks() {
        return ResponseEntity.ok(sovereignService.getMemberBanks());
    }

    @GetMapping("/reports")
    public ResponseEntity<List<ContagionSimulationReport>> getReports() {
        return ResponseEntity.ok(sovereignService.getContagionReports());
    }

    @PostMapping("/shock")
    public ResponseEntity<SovereignMacroMetrics> applyShock(@RequestBody MacroeconomicShockRequest request) {
        return ResponseEntity.ok(sovereignService.applyMacroShock(request));
    }

    public record ContagionSimulationPayload(String targetBankId, double depositRunPercent) {}

    @PostMapping("/simulate-contagion")
    public ResponseEntity<ContagionSimulationReport> simulateContagion(@RequestBody ContagionSimulationPayload payload) {
        return ResponseEntity.ok(sovereignService.simulateBankRunContagion(
                payload.targetBankId(),
                payload.depositRunPercent()
        ));
    }

    @PostMapping("/reset")
    public ResponseEntity<SovereignMacroMetrics> reset() {
        sovereignService.seedDefaultInterbankNetwork();
        return ResponseEntity.ok(sovereignService.getMacroMetrics());
    }
}
