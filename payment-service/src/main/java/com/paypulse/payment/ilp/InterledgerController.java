package com.paypulse.payment.ilp;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API Controller for W3C / RFC 4204 Interledger Protocol (ILP) Multi-Hop Settlement Engine.
 */
@RestController
@RequestMapping("/api/v1/ilp")
@CrossOrigin(origins = "*")
public class InterledgerController {

    private final InterledgerService interledgerService;

    public InterledgerController(InterledgerService interledgerService) {
        this.interledgerService = interledgerService;
    }

    @GetMapping("/packets")
    public ResponseEntity<List<IlpPaymentPacket>> getAllPackets() {
        return ResponseEntity.ok(interledgerService.getAllPackets());
    }

    @GetMapping("/packets/{packetId}")
    public ResponseEntity<IlpPaymentPacket> getPacket(@PathVariable String packetId) {
        return interledgerService.getPacket(packetId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/transfer/prepare")
    public ResponseEntity<IlpPaymentPacket> prepareTransfer(@RequestBody PrepareIlpTransferRequest request) {
        return ResponseEntity.ok(interledgerService.prepareTransfer(request));
    }

    @PostMapping("/transfer/fulfill")
    public ResponseEntity<IlpPaymentPacket> fulfillTransfer(@RequestBody FulfillIlpTransferRequest request) {
        return ResponseEntity.ok(interledgerService.fulfillTransfer(request));
    }

    @PostMapping("/transfer/expire-sweep")
    public ResponseEntity<List<IlpPaymentPacket>> sweepExpiredContracts() {
        return ResponseEntity.ok(interledgerService.sweepExpiredContracts());
    }

    @PostMapping("/time/advance")
    public ResponseEntity<Map<String, Object>> advanceSimulatedTime(@RequestParam long deltaMs) {
        interledgerService.advanceSimulatedTime(deltaMs);
        List<IlpPaymentPacket> refunded = interledgerService.sweepExpiredContracts();
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "advancedMs", deltaMs,
                "currentSimulatedTimeMs", interledgerService.getCurrentTimeMs(),
                "refundedPacketsCount", refunded.size()
        ));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetBaseline() {
        interledgerService.seedBaselineData();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Interledger Engine reset to baseline seed state"));
    }
}
