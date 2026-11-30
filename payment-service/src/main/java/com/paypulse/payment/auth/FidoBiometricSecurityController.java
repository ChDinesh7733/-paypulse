package com.paypulse.payment.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API Controller for FIDO2 WebAuthn Passwordless Cryptography and Continuous Behavioral Biometrics.
 */
@RestController
@RequestMapping("/api/v1/auth/fido")
@CrossOrigin(origins = "*")
public class FidoBiometricSecurityController {

    private final FidoBiometricSecurityService securityService;

    public FidoBiometricSecurityController(FidoBiometricSecurityService securityService) {
        this.securityService = securityService;
    }

    @GetMapping("/credentials/{userId}")
    public ResponseEntity<List<FidoCredentialRecord>> getCredentials(@PathVariable String userId) {
        return ResponseEntity.ok(securityService.getCredentialsForUser(userId));
    }

    @PostMapping("/challenge")
    public ResponseEntity<Map<String, String>> createChallenge(@RequestParam String userId) {
        String nonce = securityService.createChallengeNonce(userId);
        return ResponseEntity.ok(Map.of("userId", userId, "challengeNonce", nonce));
    }

    @PostMapping("/authenticate")
    public ResponseEntity<BiometricAuthResult> authenticate(@RequestBody BiometricAuthRequest request) {
        return ResponseEntity.ok(securityService.evaluateAuthentication(request));
    }

    @PostMapping("/step-up/verify")
    public ResponseEntity<BiometricAuthResult> verifyStepUp(
            @RequestParam String authId,
            @RequestParam String userId,
            @RequestParam long submittedCounter
    ) {
        return ResponseEntity.ok(securityService.resolveStepUpChallenge(authId, userId, submittedCounter));
    }

    @GetMapping("/ledger")
    public ResponseEntity<List<BiometricAuthResult>> getLedger() {
        return ResponseEntity.ok(securityService.getAuthLedger());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetBaseline() {
        securityService.seedBaselineData();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "FIDO2 security engine reset to baseline seed state"));
    }
}
