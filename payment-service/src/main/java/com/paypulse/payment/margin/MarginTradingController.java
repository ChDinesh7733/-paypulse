package com.paypulse.payment.margin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API Controller for Institutional FX Margin Trading, Risk Assessment, and Auto-Liquidation Engine.
 */
@RestController
@RequestMapping("/api/v1/margin")
@CrossOrigin(origins = "*")
public class MarginTradingController {

    private final MarginTradingService marginTradingService;

    public MarginTradingController(MarginTradingService marginTradingService) {
        this.marginTradingService = marginTradingService;
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<MarginAccountRecord>> getAllAccounts() {
        return ResponseEntity.ok(marginTradingService.getAllAccounts());
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<MarginAccountRecord> getAccount(@PathVariable String accountId) {
        return ResponseEntity.ok(marginTradingService.evaluateAccount(accountId));
    }

    @GetMapping("/positions")
    public ResponseEntity<List<MarginPositionRecord>> getAllPositions() {
        return ResponseEntity.ok(marginTradingService.getAllPositions());
    }

    @GetMapping("/prices")
    public ResponseEntity<Map<String, BigDecimal>> getMarkPrices() {
        return ResponseEntity.ok(marginTradingService.getMarkPrices());
    }

    @PostMapping("/positions/open")
    public ResponseEntity<MarginPositionRecord> openPosition(@RequestBody OpenPositionRequest request) {
        return ResponseEntity.ok(marginTradingService.openPosition(request));
    }

    @PostMapping("/positions/{positionId}/close")
    public ResponseEntity<MarginPositionRecord> closePosition(@PathVariable String positionId) {
        return ResponseEntity.ok(marginTradingService.closePosition(positionId));
    }

    @PostMapping("/market/shock")
    public ResponseEntity<Map<String, Object>> applyMarketShock(@RequestBody MarketPriceShockRequest request) {
        BigDecimal newPrice = marginTradingService.applyPriceShock(request.currencyPair(), request.shockPercent());
        return ResponseEntity.ok(Map.of(
                "currencyPair", request.currencyPair(),
                "shockPercent", request.shockPercent(),
                "newMarkPrice", newPrice
        ));
    }

    @PostMapping("/liquidate/evaluate")
    public ResponseEntity<List<LiquidationResult>> triggerLiquidationBot() {
        return ResponseEntity.ok(marginTradingService.evaluateAndLiquidateBreachedAccounts());
    }

    @PostMapping("/collateral/deposit")
    public ResponseEntity<MarginAccountRecord> depositCollateral(@RequestParam String accountId, @RequestParam BigDecimal amountUsd) {
        return ResponseEntity.ok(marginTradingService.depositCollateral(accountId, amountUsd));
    }

    @GetMapping("/insurance-fund")
    public ResponseEntity<Map<String, Object>> getInsuranceFund() {
        return ResponseEntity.ok(Map.of(
                "insuranceFundBalanceUsd", marginTradingService.getInsuranceFundBalance(),
                "recentLiquidations", marginTradingService.getLiquidationLog()
        ));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetBaseline() {
        marginTradingService.seedBaselineData();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Margin trading engine reset to baseline seed state"));
    }
}
