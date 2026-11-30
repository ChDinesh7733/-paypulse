package com.paypulse.payment.token;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST API for EMVCo Network Tokenization, Apple Pay / Google Pay Provisioning,
 * and Cryptogram Decryption.
 */
@RestController
@RequestMapping("/api/v1/tokens/network")
@CrossOrigin(origins = "*")
public class NetworkTokenController {

    private final NetworkTokenService tokenService;

    public NetworkTokenController(NetworkTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @GetMapping("/list")
    public ResponseEntity<List<NetworkTokenRecord>> listTokens() {
        return ResponseEntity.ok(tokenService.getAllTokens());
    }

    @PostMapping("/provision")
    public ResponseEntity<NetworkTokenRecord> provisionToken(@RequestBody Map<String, String> payload) {
        String fpan = payload.get("fpan");
        String brand = payload.getOrDefault("cardBrand", "VISA");
        String typeStr = payload.getOrDefault("tokenType", "APPLE_PAY_DPAN");
        String deviceId = payload.get("deviceId");
        NetworkTokenType type = NetworkTokenType.valueOf(typeStr);

        return ResponseEntity.ok(tokenService.provisionToken(fpan, brand, type, deviceId));
    }

    @PostMapping("/verify-cryptogram")
    public ResponseEntity<CryptogramVerificationResult> verifyCryptogram(
        @RequestBody CryptogramVerificationRequest request
    ) {
        return ResponseEntity.ok(tokenService.verifyCryptogram(request));
    }

    @PostMapping("/{tokenId}/state")
    public ResponseEntity<NetworkTokenRecord> updateState(
        @PathVariable String tokenId,
        @RequestBody Map<String, String> payload
    ) {
        TokenLifecycleState newState = TokenLifecycleState.valueOf(payload.get("state"));
        return ResponseEntity.ok(tokenService.updateTokenState(tokenId, newState));
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        List<NetworkTokenRecord> all = tokenService.getAllTokens();
        long activeCount = all.stream().filter(t -> t.state() == TokenLifecycleState.ACTIVE).count();
        long suspendedCount = all.stream().filter(t -> t.state() == TokenLifecycleState.SUSPENDED).count();

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("totalTokens", all.size());
        metrics.put("activeTokens", activeCount);
        metrics.put("suspendedTokens", suspendedCount);
        metrics.put("avgAuthApprovalUpliftBps", 320); // +3.20%
        metrics.put("liabilityShiftProtectionRatePercent", 100.0);
        return ResponseEntity.ok(metrics);
    }
}
