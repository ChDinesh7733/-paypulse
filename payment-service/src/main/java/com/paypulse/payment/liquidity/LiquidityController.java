package com.paypulse.payment.liquidity;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * REST API for Intraday Liquidity Forecasting (BCBS 248) & Central Bank Repo Operations.
 */
@RestController
@RequestMapping("/api/v1/treasury/liquidity")
@CrossOrigin(origins = "*")
@Tag(name = "Intraday Liquidity & Central Bank Repo", description = "Algorithmic cash flow forecasting, BCBS 248 compliance, stress testing, and Tri-party Repo execution")
public class LiquidityController {

    private final LiquidityForecastingService liquidityService;

    public LiquidityController(LiquidityForecastingService liquidityService) {
        this.liquidityService = liquidityService;
    }

    @GetMapping("/forecast")
    @Operation(summary = "Get 10-hour intraday liquidity forecast trajectory with BCBS 248 metrics")
    public ResponseEntity<LiquidityForecastResult> getForecast(@RequestParam(required = false) BigDecimal stressSurge) {
        LiquidityForecastResult result = liquidityService.generateForecast(stressSurge);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/stress-test")
    @Operation(summary = "Simulate liquidity stress event with unexpected outflow surge")
    public ResponseEntity<LiquidityForecastResult> simulateStress(@RequestBody Map<String, Object> request) {
        BigDecimal surge = new BigDecimal(request.getOrDefault("outflowSurge", "25000000.00").toString());
        LiquidityForecastResult result = liquidityService.generateForecast(surge);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/repo-pledge")
    @Operation(summary = "Pledge collateral at Central Bank Repo Window to restore liquidity buffers")
    public ResponseEntity<RepoCollateralOrder> executeRepo(@RequestBody Map<String, Object> request) {
        String collateralType = (String) request.getOrDefault("collateralType", "US_TREASURIES_10Y");
        BigDecimal faceValue = new BigDecimal(request.getOrDefault("faceValue", "30000000.00").toString());
        double haircut = Double.parseDouble(request.getOrDefault("haircutPercent", "2.0").toString());
        double rateBps = Double.parseDouble(request.getOrDefault("rateBps", "525.0").toString());

        RepoCollateralOrder order = liquidityService.executeRepoPledge(collateralType, faceValue, haircut, rateBps);
        return ResponseEntity.ok(order);
    }
}
