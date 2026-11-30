package com.paypulse.payment.simm;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for the Institutional Cross-Asset Synthetic Prime Brokerage & ISDA SIMM Engine.
 */
@RestController
@RequestMapping("/api/v1/simm")
@CrossOrigin(origins = "*")
public class IsdaSimmPrimeBrokerageController {

    private final IsdaSimmPrimeBrokerageService simmService;

    public IsdaSimmPrimeBrokerageController(IsdaSimmPrimeBrokerageService simmService) {
        this.simmService = simmService;
    }

    @GetMapping("/positions")
    public ResponseEntity<Collection<SyntheticPositionRecord>> getPositions() {
        return ResponseEntity.ok(simmService.getPositions());
    }

    @GetMapping("/positions/{accountId}")
    public ResponseEntity<List<SyntheticPositionRecord>> getPositionsByAccount(@PathVariable String accountId) {
        return ResponseEntity.ok(simmService.getPositionsByAccount(accountId));
    }

    @PostMapping("/positions")
    public ResponseEntity<SyntheticPositionRecord> openPosition(@RequestBody OpenSyntheticPositionRequest request) {
        return ResponseEntity.ok(simmService.openPosition(request));
    }

    @GetMapping("/margin/{accountId}")
    public ResponseEntity<SimmMarginRequirement> getAccountMargin(@PathVariable String accountId) {
        return ResponseEntity.ok(simmService.calculateSimmMargin(accountId));
    }

    @PostMapping("/price-shock")
    public ResponseEntity<List<SyntheticPositionRecord>> applyPriceShock(@RequestBody Map<String, Object> body) {
        String ticker = (String) body.get("ticker");
        BigDecimal newPrice = new BigDecimal(body.get("newPrice").toString());
        return ResponseEntity.ok(simmService.applyPriceShock(ticker, newPrice));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(simmService.getPrimeStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        simmService.reset();
        return ResponseEntity.ok(Map.of("message", "ISDA SIMM state reset to initial baseline successfully"));
    }
}
