package com.paypulse.payment.amm;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/amm")
@CrossOrigin(origins = "*")
public class AmmController {

    private final AmmService ammService;

    public AmmController(AmmService ammService) {
        this.ammService = ammService;
    }

    @GetMapping("/pools")
    public ResponseEntity<List<AmmLiquidityPoolRecord>> getPools() {
        return ResponseEntity.ok(ammService.getAllPools());
    }

    @GetMapping("/pools/{poolId}")
    public ResponseEntity<AmmLiquidityPoolRecord> getPool(@PathVariable String poolId) {
        return ammService.getPoolById(poolId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/swap")
    public ResponseEntity<AmmSwapResult> executeSwap(@RequestBody AmmSwapRequest request) {
        return ResponseEntity.ok(ammService.executeSwap(request));
    }

    @PostMapping("/liquidity/add")
    public ResponseEntity<AmmAddLiquidityResult> addLiquidity(@RequestBody AmmAddLiquidityRequest request) {
        return ResponseEntity.ok(ammService.addLiquidity(request));
    }

    @PostMapping("/liquidity/remove")
    public ResponseEntity<AmmRemoveLiquidityResult> removeLiquidity(@RequestBody AmmRemoveLiquidityRequest request) {
        return ResponseEntity.ok(ammService.removeLiquidity(request));
    }

    @GetMapping("/swaps/history")
    public ResponseEntity<List<AmmSwapResult>> getSwapHistory() {
        return ResponseEntity.ok(ammService.getSwapHistory());
    }

    @GetMapping("/impermanent-loss")
    public ResponseEntity<Map<String, Object>> getImpermanentLoss(@RequestParam(defaultValue = "1.25") BigDecimal ratio) {
        BigDecimal il = ammService.calculateImpermanentLossPct(ratio);
        return ResponseEntity.ok(Map.of(
            "priceRatio", ratio,
            "impermanentLossPct", il,
            "impermanentLossFormatted", il.toPlainString() + "%"
        ));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetPools() {
        ammService.seedInitialPools();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "AMM liquidity pools reset to baseline state"));
    }
}
