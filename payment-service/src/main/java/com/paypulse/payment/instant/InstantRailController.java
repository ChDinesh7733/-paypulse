package com.paypulse.payment.instant;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API for Real-Time Instant Payments Clearing (FedNow / UPI) & STIP Engine.
 */
@RestController
@RequestMapping("/api/v1/instant")
@CrossOrigin(origins = "*")
public class InstantRailController {

    private final InstantRailService instantRailService;

    public InstantRailController(InstantRailService instantRailService) {
        this.instantRailService = instantRailService;
    }

    @PostMapping("/send")
    public ResponseEntity<InstantPaymentResponse> sendPayment(@RequestBody InstantPaymentRequest request) {
        InstantPaymentResponse response = instantRailService.dispatchPayment(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/stip/buffer")
    public ResponseEntity<List<StipBufferedItem>> getStipBuffer() {
        return ResponseEntity.ok(instantRailService.getStipBuffer());
    }

    @PostMapping("/stip/flush")
    public ResponseEntity<Map<String, Object>> flushStipBuffer() {
        return ResponseEntity.ok(instantRailService.flushStipBuffer());
    }

    @PostMapping("/simulate-outage")
    public ResponseEntity<Map<String, Object>> toggleOutage(@RequestBody Map<String, Boolean> payload) {
        boolean active = Boolean.TRUE.equals(payload.get("active"));
        instantRailService.setSimulatedBankOutage(active);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("status", "SUCCESS");
        resp.put("simulatedBankOutage", active);
        resp.put("message", active ? "Participant bank core banking outage activated. All transactions will cutover to STIP." : "Bank systems recovered. Direct routing restored.");
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSystemStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("supportedRails", List.of(
            Map.of("code", InstantRailType.FEDNOW_US.name(), "name", InstantRailType.FEDNOW_US.getDescription(), "currency", "USD", "slaTargetMs", 500),
            Map.of("code", InstantRailType.UPI_INDIA.name(), "name", InstantRailType.UPI_INDIA.getDescription(), "currency", "INR", "slaTargetMs", 350),
            Map.of("code", InstantRailType.SEPA_INSTANT_EU.name(), "name", InstantRailType.SEPA_INSTANT_EU.getDescription(), "currency", "EUR", "slaTargetMs", 500),
            Map.of("code", InstantRailType.PIX_BRAZIL.name(), "name", InstantRailType.PIX_BRAZIL.getDescription(), "currency", "BRL", "slaTargetMs", 400)
        ));
        status.put("bankTimeoutThresholdMs", InstantRailService.BANK_TIMEOUT_THRESHOLD_MS);
        status.put("stipSingleTxCapUsd", InstantRailService.STIP_SINGLE_TX_CAP);
        status.put("stipBufferQueueSize", instantRailService.getStipBuffer().size());
        status.put("historicalReconciledCount", instantRailService.getHistoricalReconciled().size());
        status.put("isSimulatedBankOutage", instantRailService.isSimulatedBankOutage());
        return ResponseEntity.ok(status);
    }
}
