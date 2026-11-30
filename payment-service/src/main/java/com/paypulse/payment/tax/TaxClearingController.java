package com.paypulse.payment.tax;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tax")
@CrossOrigin(origins = "*")
public class TaxClearingController {

    private final ContinuousTaxClearingService taxClearingService;

    public TaxClearingController(ContinuousTaxClearingService taxClearingService) {
        this.taxClearingService = taxClearingService;
    }

    @GetMapping("/profiles")
    public ResponseEntity<List<TaxProfile>> getProfiles() {
        return ResponseEntity.ok(taxClearingService.getAllProfiles());
    }

    @GetMapping("/profiles/{merchantId}")
    public ResponseEntity<TaxProfile> getProfile(@PathVariable String merchantId) {
        return taxClearingService.getProfile(merchantId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/calculate")
    public ResponseEntity<TaxWithholdingResult> calculateTax(@RequestBody TaxCalculationRequest request) {
        TaxWithholdingResult result = taxClearingService.calculateAndClearTax(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/status")
    public ResponseEntity<TaxProfile> updateStatus(@RequestBody Map<String, String> payload) {
        String merchantId = payload.get("merchantId");
        String statusStr = payload.get("status");
        TinVerificationStatus status = TinVerificationStatus.valueOf(statusStr);
        TaxProfile updated = taxClearingService.updateTinVerificationStatus(merchantId, status);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/publication1220/batch")
    public ResponseEntity<TaxBatchFilingRecord> generateBatch(@RequestParam(defaultValue = "2026") int taxYear) {
        TaxBatchFilingRecord record = taxClearingService.generateIrsPublication1220Batch(taxYear);
        return ResponseEntity.ok(record);
    }

    @GetMapping("/history")
    public ResponseEntity<List<TaxWithholdingResult>> getHistory() {
        return ResponseEntity.ok(taxClearingService.getHistory());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetProfiles() {
        taxClearingService.seedInitialProfiles();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Tax profiles reset to baseline"));
    }
}
