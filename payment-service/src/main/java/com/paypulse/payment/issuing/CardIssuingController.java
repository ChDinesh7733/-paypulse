package com.paypulse.payment.issuing;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * REST API Controller for Modern Card Issuing & Just-In-Time Authorization Simulator.
 */
@RestController
@RequestMapping("/api/v1/issuing/cards")
@CrossOrigin(origins = "*")
public class CardIssuingController {

    private final CardIssuingService issuingService;

    public CardIssuingController(CardIssuingService issuingService) {
        this.issuingService = issuingService;
    }

    @GetMapping("/list")
    public ResponseEntity<List<IssuedCardRecord>> listCards() {
        return ResponseEntity.ok(issuingService.listIssuedCards());
    }

    @PostMapping("/issue")
    public ResponseEntity<IssuedCardRecord> issueCard(@RequestBody Map<String, Object> request) {
        String cardholderName = (String) request.getOrDefault("cardholderName", "Corporate Cardholder");
        String cardTypeStr = (String) request.getOrDefault("cardType", "VIRTUAL_RECURRING");
        CardType cardType = CardType.valueOf(cardTypeStr);
        String currency = (String) request.getOrDefault("currency", "USD");

        BigDecimal maxTx = request.containsKey("maxTransactionAmount") 
            ? new BigDecimal(request.get("maxTransactionAmount").toString()) 
            : new BigDecimal("5000.00");
        BigDecimal monthlyLimit = request.containsKey("monthlyVelocityLimit") 
            ? new BigDecimal(request.get("monthlyVelocityLimit").toString()) 
            : new BigDecimal("25000.00");

        CardSpendControl spendControl = new CardSpendControl(
            maxTx,
            monthlyLimit,
            Set.of("5734", "7372", "3000", "4722", "5943", "5812"),
            Set.of("7995", "6051", "6011", "5921"),
            Set.of("US", "GB", "IN", "DE", "SG")
        );

        IssuedCardRecord card = issuingService.issueCard(cardholderName, cardType, currency, spendControl);
        return ResponseEntity.ok(card);
    }

    @PostMapping("/jit-authorize")
    public ResponseEntity<JitAuthorizationResult> processJitAuthorization(@RequestBody JitAuthorizationRequest request) {
        JitAuthorizationResult result = issuingService.processJitAuthorization(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{cardId}/state")
    public ResponseEntity<IssuedCardRecord> updateCardState(
        @PathVariable String cardId,
        @RequestParam CardLifecycleState state
    ) {
        IssuedCardRecord updated = issuingService.toggleCardState(cardId, state);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/audit-trail")
    public ResponseEntity<List<JitAuthorizationResult>> getAuditTrail() {
        return ResponseEntity.ok(issuingService.getJitAuditTrail());
    }
}
