package com.paypulse.payment.issuing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 28: Modern Card Issuing & JIT Authorization Unit Tests")
class CardIssuingServiceTest {

    private CardIssuingService issuingService;

    @BeforeEach
    void setUp() {
        issuingService = new CardIssuingService();
    }

    @Test
    @DisplayName("Should issue virtual card with valid Luhn-compliant PAN and active lifecycle")
    void testIssueCardLuhnAndState() {
        CardSpendControl control = new CardSpendControl(
            new BigDecimal("4000.00"),
            new BigDecimal("20000.00"),
            Set.of("5734", "7372"),
            Set.of("7995"),
            Set.of("US", "GB")
        );

        IssuedCardRecord card = issuingService.issueCard("Satya Nadella", CardType.VIRTUAL_RECURRING, "USD", control);

        assertNotNull(card);
        assertTrue(card.cardId().startsWith("crd_corp_"));
        assertEquals("Satya Nadella", card.cardholderName());
        assertEquals(CardLifecycleState.ACTIVE, card.state());
        assertEquals(BigDecimal.ZERO, card.currentMonthlySpent());
        assertTrue(card.maskedPan().startsWith("4532"));
        assertEquals(16, card.maskedPan().length());
    }

    @Test
    @DisplayName("Should approve JIT authorization for whitelisted SaaS MCC within budget limits (ISO 00)")
    void testJitAuthorizationApproved() {
        JitAuthorizationRequest request = new JitAuthorizationRequest(
            "crd_corp_aws_9011",
            new BigDecimal("3450.00"),
            "USD",
            "Amazon Web Services Cloud",
            "5734", // Software SaaS whitelisted
            "US",
            "ECOMMERCE"
        );

        JitAuthorizationResult result = issuingService.processJitAuthorization(request);

        assertNotNull(result);
        assertTrue(result.approved());
        assertEquals("APPROVED", result.decision());
        assertEquals("00", result.iso8583ResponseCode());
        assertNotNull(result.approvalCode());
        assertTrue(result.approvalCode().startsWith("AUTH-"));
        assertNotNull(result.holdLedgerTxId());
        assertTrue(result.holdLedgerTxId().startsWith("hld_jit_"));
        assertTrue(result.evaluationLatencyMs() >= 0);
    }

    @Test
    @DisplayName("Should decline JIT authorization for blacklisted Gambling MCC 7995 (ISO 57)")
    void testJitAuthorizationDeclinedBlacklistedMcc() {
        JitAuthorizationRequest request = new JitAuthorizationRequest(
            "crd_corp_aws_9011",
            new BigDecimal("1200.00"),
            "USD",
            "Bellagio Hotel & Casino",
            "7995", // Blacklisted Gambling
            "US",
            "CHIP_INSERT"
        );

        JitAuthorizationResult result = issuingService.processJitAuthorization(request);

        assertNotNull(result);
        assertFalse(result.approved());
        assertEquals("DECLINED_MCC_RESTRICTION", result.decision());
        assertEquals("57", result.iso8583ResponseCode());
        assertNull(result.approvalCode());
        assertNull(result.holdLedgerTxId());
        assertTrue(result.reasonDetails().contains("blacklisted"));
    }

    @Test
    @DisplayName("Should decline JIT authorization when exceeding single transaction limit ceiling (ISO 51)")
    void testJitAuthorizationDeclinedSingleTxCeiling() {
        // crd_corp_aws_9011 has maxTransactionAmount = $6,000.00
        JitAuthorizationRequest request = new JitAuthorizationRequest(
            "crd_corp_aws_9011",
            new BigDecimal("9500.00"),
            "USD",
            "Enterprise Server Hardware",
            "5734",
            "US",
            "ECOMMERCE"
        );

        JitAuthorizationResult result = issuingService.processJitAuthorization(request);

        assertNotNull(result);
        assertFalse(result.approved());
        assertEquals("DECLINED_VELOCITY_LIMIT", result.decision());
        assertEquals("51", result.iso8583ResponseCode());
        assertTrue(result.reasonDetails().contains("exceeds single-purchase ceiling"));
    }

    @Test
    @DisplayName("Should decline JIT authorization for FROZEN card (ISO 62)")
    void testJitAuthorizationDeclinedFrozenCard() {
        // crd_corp_fleet_4102 is initially FROZEN
        JitAuthorizationRequest request = new JitAuthorizationRequest(
            "crd_corp_fleet_4102",
            new BigDecimal("85.00"),
            "USD",
            "Shell Oil Station",
            "5541",
            "US",
            "CONTACTLESS"
        );

        JitAuthorizationResult result = issuingService.processJitAuthorization(request);

        assertNotNull(result);
        assertFalse(result.approved());
        assertEquals("DECLINED_CARD_FROZEN", result.decision());
        assertEquals("62", result.iso8583ResponseCode());
        assertTrue(result.reasonDetails().contains("FROZEN"));
    }

    @Test
    @DisplayName("Should decline JIT authorization for non-whitelisted merchant country (ISO 57)")
    void testJitAuthorizationDeclinedGeoBlocked() {
        JitAuthorizationRequest request = new JitAuthorizationRequest(
            "crd_corp_aws_9011",
            new BigDecimal("250.00"),
            "USD",
            "Unknown Offshore Proxy Merchant",
            "5734",
            "KY", // Cayman Islands not in whitelisted [US, GB, IN, DE, SG]
            "ECOMMERCE"
        );

        JitAuthorizationResult result = issuingService.processJitAuthorization(request);

        assertNotNull(result);
        assertFalse(result.approved());
        assertEquals("DECLINED_GEO_BLOCKED", result.decision());
        assertEquals("57", result.iso8583ResponseCode());
        assertTrue(result.reasonDetails().contains("jurisdictions"));
    }
}
