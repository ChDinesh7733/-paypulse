package com.paypulse.payment.arbitrage;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API Controller for Algorithmic Triangular FX Arbitrage & Bellman-Ford Discovery.
 */
@RestController
@RequestMapping("/api/v1/arbitrage/triangular")
@CrossOrigin(origins = "*")
public class TriangularFxArbitrageController {

    private final TriangularFxArbitrageService arbitrageService;

    public TriangularFxArbitrageController(TriangularFxArbitrageService arbitrageService) {
        this.arbitrageService = arbitrageService;
    }

    @GetMapping("/quotes")
    public ResponseEntity<List<FxQuote>> getQuotes() {
        return ResponseEntity.ok(arbitrageService.getAllQuotes());
    }

    @GetMapping("/scan")
    public ResponseEntity<List<ArbitrageCycleOpportunity>> scanForArbitrage() {
        return ResponseEntity.ok(arbitrageService.scanForArbitrageCycles());
    }

    @PostMapping("/execute")
    public ResponseEntity<TriangularExecutionResult> executeArbitrage(@RequestBody(required = false) Map<String, Object> request) {
        BigDecimal capital = new BigDecimal("1000000.00");
        if (request != null && request.containsKey("tradeVolumeUsd")) {
            capital = new BigDecimal(request.get("tradeVolumeUsd").toString());
        }
        TriangularExecutionResult result = arbitrageService.executeTriangularArbitrage(capital);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/history")
    public ResponseEntity<List<TriangularExecutionResult>> getHistory() {
        return ResponseEntity.ok(arbitrageService.getExecutionHistory());
    }
}
