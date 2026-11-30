package com.paypulse.payment.issuing.b2b;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class B2bVirtualCardServiceTest {

    private B2bVirtualCardService cardService;

    @BeforeEach
    void setUp() {
        cardService = new B2bVirtualCardService();
    }

    @Test
    @DisplayName("Single-use burner card approves first authorization and immediately auto-burns to TERMINATED")
    void testSingleUseBurnerCardAutoBurnsOnFirstAuth() {
        B2bAuthorizationRequest req = new B2bAuthorizationRequest(
            "tok_b2b_burner_02",
            new BigDecimal("150.00"),
            "USD",
            "7372",
            "Figma Design Tool Inc",
            "mid_figma_991",
            "term_pos_01"
        );

        B2bAuthorizationResponse res = cardService.evaluateAuthorization(req);

        assertNotNull(res);
        assertEquals("APPROVED", res.status());
        assertEquals("00 (Approved)", res.isoResponseCode());
        assertEquals(B2bCardStatus.BURNED_TERMINATED, res.cardStatusPostAuth());
        assertEquals(0, res.remainingAvailableLimit().compareTo(new BigDecimal("150.00")));

        // Verify card in registry is permanently TERMINATED
        B2bVirtualCardRecord updatedCard = cardService.getCardByToken("tok_b2b_burner_02").orElseThrow();
        assertEquals(B2bCardStatus.BURNED_TERMINATED, updatedCard.cardStatus());
    }

    @Test
    @DisplayName("Subsequent transaction on previously burned card is immediately declined with ISO 54")
    void testSecondAuthOnBurnedCardDeclined() {
        // First Auth: Burn the card
        B2bAuthorizationRequest auth1 = new B2bAuthorizationRequest(
            "tok_b2b_burner_02",
            new BigDecimal("100.00"),
            "USD",
            "7372",
            "Figma Design Tool Inc",
            "mid_figma_991",
            "term_pos_01"
        );
        cardService.evaluateAuthorization(auth1);

        // Second Auth: Should be blocked by auto-burn policy
        B2bAuthorizationRequest auth2 = new B2bAuthorizationRequest(
            "tok_b2b_burner_02",
            new BigDecimal("50.00"),
            "USD",
            "7372",
            "Figma Design Tool Inc",
            "mid_figma_991",
            "term_pos_01"
        );
        B2bAuthorizationResponse res2 = cardService.evaluateAuthorization(auth2);

        assertNotNull(res2);
        assertEquals("DECLINED", res2.status());
        assertTrue(res2.isoResponseCode().startsWith("54"));
        assertTrue(res2.decisionReason().contains("burned and terminated"));
    }

    @Test
    @DisplayName("Merchant-locked ghost card strictly approves authorized vendor and declines foreign vendors with ISO 57")
    void testMerchantLockedGhostCardEnforcesMerchantDescriptor() {
        // Valid Vendor: "Amazon Web Services"
        B2bAuthorizationRequest validReq = new B2bAuthorizationRequest(
            "tok_b2b_aws_01",
            new BigDecimal("2400.00"),
            "USD",
            "7372",
            "Amazon Web Services Cloud",
            "mid_aws_001",
            "term_aws_01"
        );
        B2bAuthorizationResponse validRes = cardService.evaluateAuthorization(validReq);
        assertEquals("APPROVED", validRes.status());
        assertEquals("00 (Approved)", validRes.isoResponseCode());

        // Unauthorized Vendor: "Google Cloud Platform"
        B2bAuthorizationRequest invalidReq = new B2bAuthorizationRequest(
            "tok_b2b_aws_01",
            new BigDecimal("1200.00"),
            "USD",
            "7372",
            "Google Cloud Platform Billing",
            "mid_gcp_002",
            "term_gcp_01"
        );
        B2bAuthorizationResponse invalidRes = cardService.evaluateAuthorization(invalidReq);
        assertEquals("DECLINED", invalidRes.status());
        assertTrue(invalidRes.isoResponseCode().startsWith("57"));
        assertTrue(invalidRes.decisionReason().contains("Merchant descriptor mismatch"));
    }

    @Test
    @DisplayName("Transaction exceeding single-transaction ceiling is blocked with ISO 51")
    void testSingleTransactionCeilingEnforcement() {
        // Card has $5,000 max single limit
        B2bAuthorizationRequest req = new B2bAuthorizationRequest(
            "tok_b2b_mkt_03",
            new BigDecimal("7500.00"), // Exceeds $5,000
            "USD",
            "7311",
            "Meta Ads Platform",
            "mid_meta_001",
            "term_meta_01"
        );

        B2bAuthorizationResponse res = cardService.evaluateAuthorization(req);

        assertEquals("DECLINED", res.status());
        assertTrue(res.isoResponseCode().startsWith("51"));
        assertTrue(res.decisionReason().contains("max single-transaction ceiling"));
    }

    @Test
    @DisplayName("Prohibited MCC category (Gambling 7995) is blocked with ISO 57")
    void testProhibitedMccBlocked() {
        B2bAuthorizationRequest req = new B2bAuthorizationRequest(
            "tok_b2b_mkt_03",
            new BigDecimal("50.00"),
            "USD",
            "7995", // Gambling MCC
            "Bellagio Sportsbook",
            "mid_casino_001",
            "term_pos_01"
        );

        B2bAuthorizationResponse res = cardService.evaluateAuthorization(req);

        assertEquals("DECLINED", res.status());
        assertTrue(res.isoResponseCode().startsWith("57"));
        assertTrue(res.decisionReason().contains("prohibited MCC"));
    }
}
