package com.paypulse.payment.card;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API for Card Schemes Gateway, PCI-DSS Tokenization & ISO 8583 Bitmaps.
 */
@RestController
@RequestMapping("/api/v1/cards")
@CrossOrigin(origins = "*")
@Tag(name = "Card Scheme Gateway & ISO 8583", description = "PCI-DSS Level 1 Zero-Knowledge Tokenization Vault, ISO 8583 Bitmap Financial Messaging, and 3DS2 Dynamic Authentication")
public class CardController {

    private final CardGatewayService cardGatewayService;

    public CardController(CardGatewayService cardGatewayService) {
        this.cardGatewayService = cardGatewayService;
    }

    @PostMapping("/tokenize")
    @Operation(summary = "Tokenize a raw card PAN into a secure PCI-DSS compliant network token")
    public ResponseEntity<CardTokenizationVault.TokenizedCardRecord> tokenize(@RequestBody Map<String, String> request) {
        String pan = request.getOrDefault("cardNumber", "");
        String expMonth = request.getOrDefault("expMonth", "12");
        String expYear = request.getOrDefault("expYear", "28");

        CardTokenizationVault.TokenizedCardRecord record = cardGatewayService.getTokenizationVault().tokenize(pan, expMonth, expYear);
        return ResponseEntity.ok(record);
    }

    @PostMapping("/authorize")
    @Operation(summary = "Authorize card payment via ISO 8583 0100/0110 message with 3DS2 verification")
    public ResponseEntity<CardAuthorizationResponse> authorize(@RequestBody CardAuthorizationRequest request) {
        CardAuthorizationResponse response = cardGatewayService.authorizeCard(request);
        return ResponseEntity.ok(response);
    }
}
