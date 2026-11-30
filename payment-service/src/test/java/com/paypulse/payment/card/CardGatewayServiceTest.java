package com.paypulse.payment.card;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CardGatewayServiceTest {

    private CardTokenizationVault vault;
    private CardGatewayService cardService;

    @BeforeEach
    void setUp() {
        vault = new CardTokenizationVault();
        cardService = new CardGatewayService(vault);
    }

    @Test
    @DisplayName("Luhn algorithm validates legitimate card checksums and rejects corrupted PANs")
    void testLuhnValidation() {
        // Stripe & Visa standard test PAN: 4242 4242 4242 4242
        assertThat(vault.validateLuhn("4242424242424242")).isTrue();
        // Mastercard standard test PAN: 5555 5555 5555 4444
        assertThat(vault.validateLuhn("5555555555554444")).isTrue();

        // Corrupted check digit
        assertThat(vault.validateLuhn("4242424242424249")).isFalse();
    }

    @Test
    @DisplayName("PCI-DSS Tokenization Vault masks PAN, derives network token, and calculates SHA-256 fingerprint")
    void testCardTokenization() {
        CardTokenizationVault.TokenizedCardRecord record = vault.tokenize("4242424242424242", "12", "28");

        assertThat(record).isNotNull();
        assertThat(record.getCardBrand()).isEqualTo("VISA");
        assertThat(record.getToken()).startsWith("tok_visa_");
        assertThat(record.getMaskedPan()).isEqualTo("424242******4242");
        assertThat(record.getCardFingerprint()).hasSize(24);

        // Vault retrieve
        assertThat(vault.getToken(record.getToken())).isNotNull();
    }

    @Test
    @DisplayName("ISO 8583 Primary Bitmap generates 16-hex characters reflecting active fields")
    void testIso8583BitmapComputation() {
        Iso8583Message msg = new Iso8583Message("0100");
        msg.setField(3, "000000"); // Bit 3
        msg.setField(4, "000000050000"); // Bit 4
        msg.setField(11, "123456"); // Bit 11

        String bitmapHex = msg.computePrimaryBitmapHex();
        assertThat(bitmapHex).hasSize(16);
        // Bit 3, 4, 11 are set -> binary: 00110000 00100000 -> 30 20 ...
        assertThat(bitmapHex).startsWith("3020");
    }

    @Test
    @DisplayName("Card authorization executes in Frictionless 3DS2 flow for nominal transactions")
    void testFrictionlessCardAuthorization() {
        CardAuthorizationRequest request = new CardAuthorizationRequest();
        request.setRawCardNumber("4242424242424242");
        request.setExpMonth("12");
        request.setExpYear("28");
        request.setCvv("123");
        request.setAmount(new BigDecimal("150.00"));
        request.setCurrency("USD");
        request.setSimulateHighRisk(false);

        CardAuthorizationResponse response = cardService.authorizeCard(request);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getResponseCode()).isEqualTo("00");
        assertThat(response.getThreeDsFlow()).isEqualTo("FRICTIONLESS");
        assertThat(response.getAuthCode()).startsWith("AUTH");
        assertThat(response.getStan()).hasSize(6);
        assertThat(response.getBitmapHex()).hasSize(16);
        assertThat(response.getRawIso8583Request()).contains("0100");
        assertThat(response.getRawIso8583Response()).contains("0110");
    }

    @Test
    @DisplayName("Large amounts or high risk transactions trigger 3DS 2.2 Challenge Step-Up")
    void testChallengeStepUpForHighRisk() {
        CardAuthorizationRequest request = new CardAuthorizationRequest();
        request.setRawCardNumber("5555555555554444");
        request.setExpMonth("10");
        request.setExpYear("27");
        request.setAmount(new BigDecimal("7500.00")); // > $5,000 threshold
        request.setCurrency("USD");

        CardAuthorizationResponse response = cardService.authorizeCard(request);

        assertThat(response.getCardBrand()).isEqualTo("MASTERCARD");
        assertThat(response.getThreeDsFlow()).isEqualTo("CHALLENGE_STEP_UP");
        assertThat(response.getCavv()).isNotBlank();
        assertThat(response.getEci()).isEqualTo("05");
    }
}
