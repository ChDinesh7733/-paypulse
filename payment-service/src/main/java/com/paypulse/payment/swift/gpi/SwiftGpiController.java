package com.paypulse.payment.swift.gpi;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/swift/gpi")
@CrossOrigin(origins = "*")
public class SwiftGpiController {

    private final SwiftGpiTrackingService gpiService;

    public SwiftGpiController(SwiftGpiTrackingService gpiService) {
        this.gpiService = gpiService;
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<GpiTransactionRecord>> getTransactions() {
        return ResponseEntity.ok(gpiService.getAllTransactions());
    }

    @GetMapping("/transactions/{uetr}")
    public ResponseEntity<GpiTransactionRecord> getTransaction(@PathVariable String uetr) {
        return gpiService.getTransactionByUetr(uetr)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/initiate")
    public ResponseEntity<GpiTransactionRecord> initiatePayment(@RequestBody GpiPaymentInitiationRequest request) {
        GpiTransactionRecord record = gpiService.initiateGpiPayment(request);
        return ResponseEntity.ok(record);
    }

    @GetMapping("/history")
    public ResponseEntity<List<GpiTransactionRecord>> getHistory() {
        return ResponseEntity.ok(gpiService.getAuditTape());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetGpi() {
        gpiService.seedInitialTransactions();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "SWIFT gpi tracking directory reset to baseline"));
    }
}
