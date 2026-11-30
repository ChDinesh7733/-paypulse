package com.paypulse.payment.repo;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API Controller for SIFMA GMRA Tri-Party Repurchase Agreement (Repo) and Collateral Management Clearinghouse.
 */
@RestController
@RequestMapping("/api/v1/repo")
@CrossOrigin(origins = "*")
public class TriPartyRepoController {

    private final TriPartyRepoService repoService;

    public TriPartyRepoController(TriPartyRepoService repoService) {
        this.repoService = repoService;
    }

    @GetMapping("/trades")
    public ResponseEntity<List<RepoTradeRecord>> getAllTrades() {
        return ResponseEntity.ok(repoService.getAllTrades());
    }

    @GetMapping("/trades/{tradeId}")
    public ResponseEntity<RepoTradeRecord> getTrade(@PathVariable String tradeId) {
        return repoService.getTrade(tradeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/trades/book")
    public ResponseEntity<RepoTradeRecord> bookTrade(@RequestBody BookRepoTradeRequest request) {
        return ResponseEntity.ok(repoService.bookTrade(request));
    }

    @PostMapping("/collateral/shock")
    public ResponseEntity<List<RepoTradeRecord>> applyCollateralShock(@RequestBody CollateralPriceShockRequest request) {
        return ResponseEntity.ok(repoService.applyCollateralPriceShock(request.isin(), request.priceDropPercent()));
    }

    @PostMapping("/trades/{tradeId}/top-up")
    public ResponseEntity<RepoTradeRecord> pledgeTopUp(
            @PathVariable String tradeId,
            @RequestBody CollateralItemInput additionalCollateral
    ) {
        return ResponseEntity.ok(repoService.pledgeTopUpCollateral(new MarginTopUpRequest(tradeId, additionalCollateral)));
    }

    @PostMapping("/trades/{tradeId}/settle")
    public ResponseEntity<RepoTradeRecord> settleMaturity(@PathVariable String tradeId) {
        return ResponseEntity.ok(repoService.settleMaturity(tradeId));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetBaseline() {
        repoService.seedBaselineData();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Tri-Party Repo Engine reset to baseline state"));
    }
}
