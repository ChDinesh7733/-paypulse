package com.paypulse.payment.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FidoBiometricSecurityServiceTest {

    private FidoBiometricSecurityService service;

    @BeforeEach
    void setUp() {
        service = new FidoBiometricSecurityService();
    }

    @Test
    @DisplayName("Verify Baseline Seeding and Registered Credentials Store")
    void testBaselineSeedingAndCredentialsStore() {
        List<FidoCredentialRecord> aliceCreds = service.getCredentialsForUser("USR-TREASURY-ALICE");
        assertEquals(2, aliceCreds.size());

        FidoCredentialRecord yubi = aliceCreds.get(0);
        assertEquals("FIDO-CRED-1001", yubi.credentialId());
        assertEquals(FidoCredentialType.YUBIKEY_HARDWARE_TOKEN, yubi.credentialType());
        assertEquals(1042, yubi.signatureCounter());

        List<FidoCredentialRecord> bobCreds = service.getCredentialsForUser("USR-DEALER-BOB");
        assertEquals(1, bobCreds.size());
        assertEquals(FidoCredentialType.WINDOWS_HELLO_TPM, bobCreds.get(0).credentialType());
    }

    @Test
    @DisplayName("Verify Cryptographic 32-Byte Challenge Nonce Generation")
    void testChallengeNonceGeneration() {
        String nonce = service.createChallengeNonce("USR-TREASURY-ALICE");
        assertNotNull(nonce);
        assertEquals(64, nonce.length(), "32-byte nonce must be 64 hexadecimal characters");
    }

    @Test
    @DisplayName("Verify Natural Typist Telemetry Yields Low Risk Trusted Approval")
    void testNormalTypistYieldsLowRisk() {
        List<KeystrokeSample> normalSamples = List.of(
                new KeystrokeSample(82.0, 105.0, "T"),
                new KeystrokeSample(88.0, 112.0, "r"),
                new KeystrokeSample(84.0, 108.0, "a"),
                new KeystrokeSample(86.0, 110.0, "n"),
                new KeystrokeSample(85.0, 115.0, "s")
        );

        BiometricAuthRequest req = new BiometricAuthRequest(
                "USR-TREASURY-ALICE",
                "STANDARD_MERCHANT_PAYOUT",
                new BigDecimal("2500.00"),
                normalSamples,
                "dummy_nonce",
                null,
                null
        );

        BiometricAuthResult result = service.evaluateAuthentication(req);
        assertEquals(BiometricRiskLevel.LOW_TRUSTED, result.riskLevel());
        assertFalse(result.stepUpRequired());
        assertEquals("APPROVED", result.status());
        assertTrue(result.anomalyScore() < 35.0, "Normal typist anomaly score must be below 35%");
    }

    @Test
    @DisplayName("Verify Synthetic Bot / Clipboard Paste Detected and Blocked")
    void testSyntheticBotDetectedAndBlocked() {
        // Headless browser automation or clipboard paste has ~0ms dwell time
        List<KeystrokeSample> botSamples = List.of(
                new KeystrokeSample(0.5, 2.0, "A"),
                new KeystrokeSample(0.0, 1.0, "u"),
                new KeystrokeSample(1.0, 3.0, "t"),
                new KeystrokeSample(0.0, 1.0, "o")
        );

        BiometricAuthRequest req = new BiometricAuthRequest(
                "USR-TREASURY-ALICE",
                "CREDENTIAL_LOGIN",
                BigDecimal.ZERO,
                botSamples,
                "dummy_nonce",
                null,
                null
        );

        BiometricAuthResult result = service.evaluateAuthentication(req);
        assertEquals(BiometricRiskLevel.BLOCKED_MALICIOUS, result.riskLevel());
        assertTrue(result.stepUpRequired());
        assertEquals("REJECTED_BOT", result.status());
        assertTrue(result.decisionReason().contains("Synthetic bot activity"));
        assertTrue(result.anomalyScore() > 90.0);
    }

    @Test
    @DisplayName("Verify High-Value Wire Transfer Triggers Mandatory Step-Up")
    void testHighValueWireTriggersStepUp() {
        List<KeystrokeSample> normalSamples = List.of(
                new KeystrokeSample(85.0, 110.0, "W"),
                new KeystrokeSample(85.0, 110.0, "i"),
                new KeystrokeSample(85.0, 110.0, "r"),
                new KeystrokeSample(85.0, 110.0, "e")
        );

        // $500,000 wholesale wire transfer
        BiometricAuthRequest req = new BiometricAuthRequest(
                "USR-TREASURY-ALICE",
                "WHOLESALE_WIRE_DISBURSEMENT",
                new BigDecimal("500000.00"),
                normalSamples,
                "dummy_nonce",
                null,
                null
        );

        BiometricAuthResult result = service.evaluateAuthentication(req);
        assertEquals(BiometricRiskLevel.HIGH_RISK_STEPUP_REQUIRED, result.riskLevel());
        assertTrue(result.stepUpRequired());
        assertEquals("STEP_UP_CHALLENGE_ISSUED", result.status());
        assertTrue(result.decisionReason().contains("$100,000 threshold"));
    }

    @Test
    @DisplayName("Verify Erratic Cadence Triggers Behavioral Anomaly Step-Up")
    void testErraticCadenceTriggersStepUp() {
        // Extremely hesitant typing (mean flight ~350ms vs 110ms baseline)
        List<KeystrokeSample> erraticSamples = List.of(
                new KeystrokeSample(150.0, 320.0, "P"),
                new KeystrokeSample(160.0, 360.0, "a"),
                new KeystrokeSample(140.0, 340.0, "s"),
                new KeystrokeSample(170.0, 380.0, "s")
        );

        BiometricAuthRequest req = new BiometricAuthRequest(
                "USR-TREASURY-ALICE",
                "CHANGE_SETTLEMENT_DESTINATION",
                new BigDecimal("5000.00"),
                erraticSamples,
                "dummy_nonce",
                null,
                null
        );

        BiometricAuthResult result = service.evaluateAuthentication(req);
        assertEquals(BiometricRiskLevel.HIGH_RISK_STEPUP_REQUIRED, result.riskLevel());
        assertTrue(result.stepUpRequired());
        assertTrue(result.anomalyScore() > 65.0);
    }

    @Test
    @DisplayName("Verify Signature Counter Monotonicity Rejects Replay Attacks")
    void testReplayAttackRejectedWithNonMonotonicCounter() {
        // Alice's primary YubiKey counter is currently 1042. Replaying with counter = 1042 or 1040 must fail.
        SecurityException ex = assertThrows(SecurityException.class, () ->
                service.resolveStepUpChallenge("AUTH-001", "USR-TREASURY-ALICE", 1042)
        );
        assertTrue(ex.getMessage().contains("Replay attack detected"));
    }

    @Test
    @DisplayName("Verify Successful Hardware Step-Up Clearance via Monotonic Counter")
    void testSuccessfulHardwareStepUpClearance() {
        // Submit valid incremented counter 1043
        BiometricAuthResult cleared = service.resolveStepUpChallenge("AUTH-001", "USR-TREASURY-ALICE", 1043);
        assertNotNull(cleared);
        assertEquals("APPROVED", cleared.status());
        assertFalse(cleared.stepUpRequired());
        assertTrue(cleared.hardwareVerified());
        assertTrue(cleared.decisionReason().contains("1043"));

        // Verify updated counter in credentials store
        FidoCredentialRecord updated = service.getCredentialsForUser("USR-TREASURY-ALICE").get(0);
        assertEquals(1043, updated.signatureCounter());
    }
}
