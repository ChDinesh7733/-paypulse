package com.paypulse.payment.payout;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API Controller for Automated Merchant Settlements & Multi-Rail Instant Payouts.
 */
@RestController
@RequestMapping("/api/v1/payouts/merchants")
@CrossOrigin(origins = "*")
public class MerchantPayoutController {

    private final MerchantPayoutService payoutService;

    public MerchantPayoutController(MerchantPayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @GetMapping("/balances")
    public ResponseEntity<List<MerchantBalanceRecord>> listBalances() {
        return ResponseEntity.ok(payoutService.listMerchantBalances());
    }

    @PostMapping("/execute")
    public ResponseEntity<PayoutExecutionResult> executePayout(@RequestBody Map<String, Object> request) {
        String merchantId = (String) request.getOrDefault("merchantId", "acct_merch_shopify_01");
        BigDecimal amount = new BigDecimal(request.getOrDefault("amount", "5000.00").toString());
        String railStr = (String) request.getOrDefault("rail", "FEDNOW_RTP");
        PayoutRail rail = PayoutRail.valueOf(railStr);
        String destination = (String) request.getOrDefault("destinationAccountMasked", "•••• 4242");

        PayoutExecutionResult result = payoutService.executePayout(new PayoutRequest(merchantId, amount, rail, destination));
        return ResponseEntity.ok(result);
    }

    @PostMapping("/release-reserves")
    public ResponseEntity<MerchantBalanceRecord> releaseReserves(@RequestParam(defaultValue = "acct_merch_shopify_01") String merchantId) {
        MerchantBalanceRecord updated = payoutService.releaseMaturedReserves(merchantId);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/history")
    public ResponseEntity<List<PayoutExecutionResult>> getHistory() {
        return ResponseEntity.ok(payoutService.getPayoutHistory());
    }
}
