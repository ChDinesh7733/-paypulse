package com.paypulse.payment.token;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NetworkTokenServiceTest {

    private NetworkTokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new NetworkTokenService();
    }

    @Test
    @DisplayName("In-app provisioning generates valid EMVCo DPAN and 29-character Payment Account Reference (PAR)")
    void testProvisionNetworkToken() {
        NetworkTokenRecord token = tokenService.provisionToken(
            "4242424242424242",
            "VISA",
            NetworkTokenType.APPLE_PAY_DPAN,
            "device_iphone_16_se_test"
        );

        assertThat(token).isNotNull();
        assertThat(token.maskedDpan()).startsWith("424242******");
        assertThat(token.fpanLast4()).isEqualTo("4242");
        assertThat(token.cardBrand()).isEqualTo("VISA");
        assertThat(token.state()).isEqualTo(TokenLifecycleState.ACTIVE);

        // Verify PAR format: 29-character global identifier starting with V001
        assertThat(token.paymentAccountReference()).hasSize(29);
        assertThat(token.paymentAccountReference()).startsWith("V001");
        assertThat(token.tokenRequestorId()).isEqualTo(NetworkTokenType.APPLE_PAY_DPAN.getDefaultTrid());
    }

    @Test
    @DisplayName("Dynamic cryptogram with ECI 05 grants 100% issuer liability shift and +3.2% auth uplift")
    void testVerifyCryptogramWithLiabilityShift() {
        CryptogramVerificationRequest req = new CryptogramVerificationRequest(
            "tok_net_apple_pay_01",
            "AgAAAAAABl8AAAAAAAAAAAAAAAA=",
            "05", // Fully authenticated
            "04a1b2c3d4e5f6...",
            new BigDecimal("120.00"),
            "USD"
        );

        CryptogramVerificationResult result = tokenService.verifyCryptogram(req);

        assertThat(result).isNotNull();
        assertThat(result.isValid()).isTrue();
        assertThat(result.eci()).isEqualTo("05");
        assertThat(result.liabilityShiftGranted()).isTrue();
        assertThat(result.authApprovalUpliftBps()).isEqualTo(320); // +3.20%
        assertThat(result.paymentAccountReference()).isNotBlank();
        assertThat(result.cryptographicAuditSignature()).hasSize(64); // SHA-256
    }

    @Test
    @DisplayName("Cryptogram replay attack is detected and strictly rejected")
    void testReplayAttackDefense() {
        String oneTimeCryptogram = "AgAAAAAABl8REPLAYTESTTOKEN123=";

        CryptogramVerificationRequest req1 = new CryptogramVerificationRequest(
            "tok_net_apple_pay_01",
            oneTimeCryptogram,
            "05",
            "04a1b2...",
            new BigDecimal("75.00"),
            "USD"
        );

        // First verification: SUCCESS
        CryptogramVerificationResult res1 = tokenService.verifyCryptogram(req1);
        assertThat(res1.isValid()).isTrue();

        // Second verification with REUSED cryptogram: MUST BE REJECTED
        CryptogramVerificationRequest req2 = new CryptogramVerificationRequest(
            "tok_net_apple_pay_01",
            oneTimeCryptogram,
            "05",
            "04a1b2...",
            new BigDecimal("75.00"),
            "USD"
        );

        CryptogramVerificationResult res2 = tokenService.verifyCryptogram(req2);
        assertThat(res2.isValid()).isFalse();
        assertThat(res2.liabilityShiftGranted()).isFalse();
        assertThat(res2.failureReason()).contains("replay attack detected");
    }

    @Test
    @DisplayName("Suspended token rejects dynamic cryptogram verification until resumed")
    void testTokenLifecycleSuspension() {
        String tokenId = "tok_net_google_pay_02";

        // Suspend token
        tokenService.updateTokenState(tokenId, TokenLifecycleState.SUSPENDED);

        CryptogramVerificationRequest req = new CryptogramVerificationRequest(
            tokenId,
            "AgAAAAAABl8SUSPENDEDTEST1234=",
            "05",
            "04a1b2...",
            new BigDecimal("50.00"),
            "USD"
        );

        CryptogramVerificationResult result = tokenService.verifyCryptogram(req);
        assertThat(result.isValid()).isFalse();
        assertThat(result.failureReason()).contains("Token is not active");

        // Resume token
        tokenService.updateTokenState(tokenId, TokenLifecycleState.ACTIVE);

        CryptogramVerificationRequest req2 = new CryptogramVerificationRequest(
            tokenId,
            "AgAAAAAABl8RESUMEDTEST56789=",
            "05",
            "04a1b2...",
            new BigDecimal("50.00"),
            "USD"
        );

        CryptogramVerificationResult res2 = tokenService.verifyCryptogram(req2);
        assertThat(res2.isValid()).isTrue();
    }

    @Test
    @DisplayName("Corrupted PAN with invalid Luhn check is rejected during provisioning")
    void testInvalidLuhnPanRejection() {
        assertThatThrownBy(() -> tokenService.provisionToken(
            "4242424242424249", // Corrupted check digit
            "VISA",
            NetworkTokenType.APPLE_PAY_DPAN,
            "dev_01"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Luhn checksum");
    }
}
