package com.paypulse.payment.issuing.b2b;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/issuing/b2b")
@CrossOrigin(origins = "*")
public class B2bCardController {

    private final B2bVirtualCardService cardService;

    public B2bCardController(B2bVirtualCardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping("/cards")
    public ResponseEntity<List<B2bVirtualCardRecord>> getCards() {
        return ResponseEntity.ok(cardService.getAllCards());
    }

    @PostMapping("/provision")
    public ResponseEntity<B2bVirtualCardRecord> provisionCard(@RequestBody Map<String, Object> payload) {
        String cardholder = (String) payload.getOrDefault("cardholderName", "Corporate User");
        String department = (String) payload.getOrDefault("department", "Operations");
        String typeStr = (String) payload.getOrDefault("cardType", "SINGLE_USE_BURNER");
        B2bCardType cardType = B2bCardType.valueOf(typeStr);

        BigDecimal singleLimit = new BigDecimal(payload.getOrDefault("maxSingleTxAmount", "1000.00").toString());
        BigDecimal velocityLimit = new BigDecimal(payload.getOrDefault("monthlyVelocityLimit", "5000.00").toString());
        String lockedMerchant = (String) payload.get("lockedMerchantDescriptor");

        @SuppressWarnings("unchecked")
        List<String> allowedMcc = (List<String>) payload.getOrDefault("allowedMccList", List.of("7372", "5734"));

        SpendRulePolicy policy = new SpendRulePolicy(
            singleLimit,
            velocityLimit,
            velocityLimit.multiply(new BigDecimal("2")),
            allowedMcc,
            List.of("7995", "5921"),
            lockedMerchant,
            true
        );

        B2bVirtualCardRecord card = cardService.provisionCard(cardholder, department, cardType, policy);
        return ResponseEntity.ok(card);
    }

    @PostMapping("/authorize")
    public ResponseEntity<B2bAuthorizationResponse> authorizeTransaction(@RequestBody B2bAuthorizationRequest request) {
        B2bAuthorizationResponse response = cardService.evaluateAuthorization(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/status")
    public ResponseEntity<B2bVirtualCardRecord> updateStatus(@RequestBody Map<String, String> payload) {
        String cardId = payload.get("cardId");
        String statusStr = payload.get("status");
        B2bCardStatus status = B2bCardStatus.valueOf(statusStr);
        B2bVirtualCardRecord updated = cardService.updateCardStatus(cardId, status);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/history")
    public ResponseEntity<List<B2bAuthorizationResponse>> getHistory() {
        return ResponseEntity.ok(cardService.getAuditLog());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetFleet() {
        cardService.seedInitialFleet();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "B2B card fleet reset to factory baseline"));
    }
}
