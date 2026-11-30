package com.paypulse.payment.payout;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 31: Merchant Multi-Rail Payout & Rolling Reserve Tests")
class MerchantPayoutServiceTest {

    private MerchantPayoutService payoutService;

    @BeforeEach
    void setUp() {
        payoutService = new MerchantPayoutService();
    }

    @Test
    @DisplayName("Should execute Visa Direct Push-to-Card (OCT) instant payout with 1.5% fee cap and sub-second settlement")
    void testVisaDirectOctInstantPayout() {
        PayoutRequest request = new PayoutRequest(
            "acct_merch_shopify_01",
            new BigDecimal("1000.00"),
            PayoutRail.VISA_DIRECT_OCT,
            "•••• 9011"
        );

        PayoutExecutionResult result = payoutService.executePayout(request);

        assertNotNull(result);
        assertEquals(PayoutStatus.SETTLED, result.status());
        assertEquals("00", result.isoResponseCode());
        assertEquals(new BigDecimal("1000.00"), result.grossAmount());
        // 1.5% of 1000 = $15.00 (hits $15 cap)
        assertEquals(new BigDecimal("15.00"), result.feeDeducted());
        assertEquals(new BigDecimal("985.00"), result.netPayoutAmount());
        assertTrue(result.networkReference().startsWith("OCT-REF-"));
        assertTrue(result.batchHash().startsWith("0x"));
        assertTrue(result.settlementLatencyMs() >= 0);
    }

    @Test
    @DisplayName("Should execute FedNow RTP real-time payout with flat $0.25 fee")
    void testFedNowRtpPayout() {
        PayoutRequest request = new PayoutRequest(
            "acct_merch_shopify_01",
            new BigDecimal("2000.00"),
            PayoutRail.FEDNOW_RTP,
            "•••• 4812"
        );

        PayoutExecutionResult result = payoutService.executePayout(request);

        assertNotNull(result);
        assertEquals(PayoutStatus.SETTLED, result.status());
        assertEquals(new BigDecimal("0.25"), result.feeDeducted());
        assertEquals(new BigDecimal("1999.75"), result.netPayoutAmount());
        assertTrue(result.networkReference().startsWith("FED-RTP-"));
    }

    @Test
    @DisplayName("Should execute Standard ACH T+1 batch payout with zero processing fees")
    void testStandardAchZeroFee() {
        PayoutRequest request = new PayoutRequest(
            "acct_merch_shopify_01",
            new BigDecimal("5000.00"),
            PayoutRail.STANDARD_ACH_T1,
            "•••• 4812"
        );

        PayoutExecutionResult result = payoutService.executePayout(request);

        assertNotNull(result);
        assertEquals(PayoutStatus.SETTLED, result.status());
        assertEquals(BigDecimal.ZERO.setScale(2), result.feeDeducted());
        assertEquals(new BigDecimal("5000.00"), result.netPayoutAmount());
        assertTrue(result.networkReference().startsWith("ACH-BAT-"));
    }

    @Test
    @DisplayName("Should reject payout request exceeding merchant available balance with ISO 51")
    void testInsufficientAvailableBalance() {
        // acct_merch_shopify_01 available balance is $128,250.00
        PayoutRequest request = new PayoutRequest(
            "acct_merch_shopify_01",
            new BigDecimal("200000.00"),
            PayoutRail.FEDNOW_RTP,
            "•••• 4812"
        );

        PayoutExecutionResult result = payoutService.executePayout(request);

        assertNotNull(result);
        assertEquals(PayoutStatus.FAILED_INSUFFICIENT_FUNDS, result.status());
        assertEquals("51", result.isoResponseCode());
        assertEquals(BigDecimal.ZERO, result.netPayoutAmount());
    }

    @Test
    @DisplayName("Should release mature rolling reserve funds into merchant available payout balance")
    void testReleaseMaturedReserves() {
        // Initial reserve is $14,250.00; available is $128,250.00
        MerchantBalanceRecord updated = payoutService.releaseMaturedReserves("acct_merch_shopify_01");

        assertNotNull(updated);
        // 50% of 14,250 = $7,125.00
        assertEquals(new BigDecimal("7125.00"), updated.rollingReserveBalance());
        assertEquals(new BigDecimal("135375.00"), updated.availableBalance());
    }
}
