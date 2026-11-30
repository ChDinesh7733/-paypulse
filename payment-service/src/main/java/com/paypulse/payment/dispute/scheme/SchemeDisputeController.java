package com.paypulse.payment.dispute.scheme;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for Visa Resolve Online (VROL) and Mastercard MasterCom dispute administration.
 */
@RestController
@RequestMapping("/api/v1/disputes/scheme")
@CrossOrigin(origins = "*")
public class SchemeDisputeController {

    private final SchemeDisputeService schemeDisputeService;

    public SchemeDisputeController(SchemeDisputeService schemeDisputeService) {
        this.schemeDisputeService = schemeDisputeService;
    }

    @GetMapping("/cases")
    public ResponseEntity<List<DisputeCase>> getAllCases() {
        return ResponseEntity.ok(schemeDisputeService.getAllCases());
    }

    @GetMapping("/cases/{disputeId}")
    public ResponseEntity<DisputeCase> getCaseById(@PathVariable String disputeId) {
        return schemeDisputeService.getCaseById(disputeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/cases/{disputeId}/evaluate-ce30")
    public ResponseEntity<CompellingEvidenceEngine.EvaluationResult> evaluateCe30(
            @PathVariable String disputeId) {
        return ResponseEntity.ok(schemeDisputeService.evaluateCe30(disputeId));
    }

    public record RepresentmentRequest(String evidenceText) {}

    @PostMapping("/cases/{disputeId}/representment")
    public ResponseEntity<DisputeCase> submitRepresentment(
            @PathVariable String disputeId,
            @RequestBody(required = false) RepresentmentRequest request) {
        String text = request != null ? request.evidenceText() : null;
        return ResponseEntity.ok(schemeDisputeService.submitRepresentment(disputeId, text));
    }

    public record ArbitrationRequest(Boolean forceWin) {}

    @PostMapping("/cases/{disputeId}/simulate-arbitration")
    public ResponseEntity<DisputeCase> simulateArbitration(
            @PathVariable String disputeId,
            @RequestBody(required = false) ArbitrationRequest request) {
        Boolean forceWin = request != null ? request.forceWin() : null;
        return ResponseEntity.ok(schemeDisputeService.simulateArbitrationVerdict(disputeId, forceWin));
    }

    public record IncomingDisputeRequest(
            String cardholderName,
            String network,
            String reason,
            double amount
    ) {}

    @PostMapping("/simulate-incoming")
    public ResponseEntity<DisputeCase> simulateIncoming(
            @RequestBody(required = false) IncomingDisputeRequest request) {
        String name = request != null ? request.cardholderName() : "Arthur Dent";
        String net = request != null ? request.network() : "VISA";
        String reason = request != null ? request.reason() : "10.4";
        double amount = request != null ? request.amount() : 550.0;

        return ResponseEntity.ok(schemeDisputeService.simulateIncomingDispute(name, net, reason, amount));
    }
}
