package com.paypulse.payment.pricing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterchangePricingServiceTest {

    private InterchangePricingService pricingService;

    @BeforeEach
    void setUp() {
        pricingService = new InterchangePricingService();
        pricingService.clearHistoryForTesting();
    }

    @Test
    @DisplayName("Dodd-Frank Durbin Amendment statutory cap strictly limits regulated debit interchange")
    void testDurbinAmendmentStatutoryCap() {
        BigDecimal gross = new BigDecimal("100.00");
        InterchangePricingQuote quote = pricingService.calculateQuote(gross, CardTier.US_REGULATED_DEBIT_DURBIN);

        assertThat(quote).isNotNull();
        assertThat(quote.isDurbinRegulated()).isTrue();
        // Interchange: $100 * 0.05% + $0.22 = $0.05 + $0.22 = $0.27
        assertThat(quote.interchangeFeeUsd()).isEqualByComparingTo("0.27");
        // Scheme: $100 * 0.13% = $0.13
        assertThat(quote.schemeAssessmentFeeUsd()).isEqualByComparingTo("0.13");
        // Markup: $100 * 0.20% + $0.05 = $0.25
        assertThat(quote.processorMarkupUsd()).isEqualByComparingTo("0.25");
        // Total IC++: 0.27 + 0.13 + 0.25 = $0.65
        assertThat(quote.totalAcquiringCostUsd()).isEqualByComparingTo("0.65");
        // Blended Flat comparison: $100 * 2.9% + $0.30 = $3.20
        assertThat(quote.blendedFlatComparisonCostUsd()).isEqualByComparingTo("3.20");
        // Cost savings: $3.20 - $0.65 = $2.55
        assertThat(quote.costSavingsUsd()).isEqualByComparingTo("2.55");
        assertThat(quote.effectiveRatePercent()).isEqualByComparingTo("0.65");
    }

    @Test
    @DisplayName("Consumer credit card calculates standard non-regulated interchange and markup")
    void testConsumerCreditInterchange() {
        BigDecimal gross = new BigDecimal("200.00");
        InterchangePricingQuote quote = pricingService.calculateQuote(gross, CardTier.US_CONSUMER_CREDIT);

        assertThat(quote.isDurbinRegulated()).isFalse();
        // Interchange: $200 * 1.85% + $0.10 = $3.70 + $0.10 = $3.80
        assertThat(quote.interchangeFeeUsd()).isEqualByComparingTo("3.80");
        // Scheme: $200 * 0.15% = $0.30
        assertThat(quote.schemeAssessmentFeeUsd()).isEqualByComparingTo("0.30");
        // Markup: $200 * 0.25% + $0.05 = $0.50 + $0.05 = $0.55
        assertThat(quote.processorMarkupUsd()).isEqualByComparingTo("0.55");
        // Total acquiring cost: 3.80 + 0.30 + 0.55 = $4.65
        assertThat(quote.totalAcquiringCostUsd()).isEqualByComparingTo("4.65");
    }

    @Test
    @DisplayName("Commercial corporate purchasing card calculates Tier 3 B2B rates")
    void testCommercialCorporateInterchange() {
        BigDecimal gross = new BigDecimal("1000.00");
        InterchangePricingQuote quote = pricingService.calculateQuote(gross, CardTier.US_COMMERCIAL_CORPORATE);

        assertThat(quote.isDurbinRegulated()).isFalse();
        // Interchange: $1000 * 2.65% + $0.10 = $26.50 + $0.10 = $26.60
        assertThat(quote.interchangeFeeUsd()).isEqualByComparingTo("26.60");
        assertThat(quote.schemeAssessmentFeeUsd()).isEqualByComparingTo("1.50");
    }

    @Test
    @DisplayName("Marketplace split settlement guarantees zero floating drift and atomic double-entry equality")
    void testMarketplaceSplitSettlementZeroDrift() {
        MarketplaceSplitRequest req = new MarketplaceSplitRequest(
            "acct_uber_rideshare",
            "acct_driver_partner_449",
            CardTier.US_REGULATED_DEBIT_DURBIN,
            new BigDecimal("50.00"),
            1500, // 15.00% Platform Commission ($7.50)
            500   // 5.00% Rolling Risk Reserve ($2.50)
        );

        MarketplaceSplitSettlement settlement = pricingService.executeMarketplaceSplit(req);

        assertThat(settlement).isNotNull();
        assertThat(settlement.grossAmountUsd()).isEqualByComparingTo("50.00");
        assertThat(settlement.platformCommissionUsd()).isEqualByComparingTo("7.50");
        assertThat(settlement.rollingReserveWithheldUsd()).isEqualByComparingTo("2.50");

        // Verify zero-drift invariant: NetVendor + Commission + Reserve + AcquiringCost == Gross
        BigDecimal sumOfParts = settlement.netSubMerchantPayoutUsd()
            .add(settlement.platformCommissionUsd())
            .add(settlement.rollingReserveWithheldUsd())
            .add(settlement.clearingEscrowUsd());

        assertThat(sumOfParts).isEqualByComparingTo(settlement.grossAmountUsd());

        // Verify double-entry ledger entries map
        assertThat(settlement.ledgerEntriesSummary()).containsKey("DEBIT:CUSTOMER_RECEIVABLE");
        assertThat(settlement.ledgerEntriesSummary()).containsKey("CREDIT:VENDOR_AVAILABLE_PAYOUT");
        assertThat(settlement.ledgerEntriesSummary()).containsKey("CREDIT:PLATFORM_COMMISSION_REVENUE");
        assertThat(settlement.ledgerEntriesSummary()).containsKey("CREDIT:VENDOR_ROLLING_RESERVE_ESCROW");
        assertThat(settlement.ledgerEntriesSummary()).containsKey("CREDIT:SCHEME_CLEARING_PAYABLE");

        // Verify history tracking
        assertThat(pricingService.getHistoricalSettlements()).hasSize(1);
    }

    @Test
    @DisplayName("Negative amounts or invalid basis points throw IllegalArgumentException")
    void testInputValidation() {
        assertThatThrownBy(() -> pricingService.calculateQuote(BigDecimal.ZERO, CardTier.US_CONSUMER_CREDIT))
            .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new MarketplaceSplitRequest(
            "p1", "s1", CardTier.US_REGULATED_DEBIT_DURBIN, new BigDecimal("-50.00"), 1000, 500
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new MarketplaceSplitRequest(
            "p1", "s1", CardTier.US_REGULATED_DEBIT_DURBIN, new BigDecimal("50.00"), 15000, 500
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
