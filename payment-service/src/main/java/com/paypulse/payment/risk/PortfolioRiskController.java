package com.paypulse.payment.risk;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST API for Real-Time Value-at-Risk (VaR), Monte Carlo Simulation, and Basel III Stress Testing.
 */
@RestController
@RequestMapping("/api/v1/risk")
@CrossOrigin(origins = "*")
public class PortfolioRiskController {

    private final PortfolioRiskService riskService;

    public PortfolioRiskController(PortfolioRiskService riskService) {
        this.riskService = riskService;
    }

    @GetMapping("/var")
    public ResponseEntity<VarCalculationResult> getRiskMetrics() {
        return ResponseEntity.ok(riskService.calculateRisk(null));
    }

    @PostMapping("/stress-test")
    public ResponseEntity<VarCalculationResult> applyStressScenario(@RequestBody Map<String, String> payload) {
        String scenarioName = payload.getOrDefault("scenario", "BASELINE_NORMAL");
        StressScenario scenario = StressScenario.valueOf(scenarioName);
        riskService.setActiveScenario(scenario);
        return ResponseEntity.ok(riskService.calculateRisk(scenario));
    }

    @GetMapping("/scenarios")
    public ResponseEntity<List<Map<String, Object>>> getScenarios() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (StressScenario s : StressScenario.values()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("name", s.name());
            map.put("title", s.getTitle());
            map.put("description", s.getDescription());
            map.put("volatilityAnnualized", s.getVolatilityAnnualized());
            map.put("assetShockPercent", s.getAssetShockPercent());
            map.put("depositOutflowPercent", s.getDepositOutflowPercent());
            list.add(map);
        }
        return ResponseEntity.ok(list);
    }

    @PostMapping("/reset")
    public ResponseEntity<VarCalculationResult> resetScenario() {
        riskService.setActiveScenario(StressScenario.BASELINE_NORMAL);
        return ResponseEntity.ok(riskService.calculateRisk(StressScenario.BASELINE_NORMAL));
    }
}
