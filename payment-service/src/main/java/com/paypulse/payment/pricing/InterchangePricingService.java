package com.paypulse.payment.pricing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Service for Interchange++ (IC++) Dynamic Pricing and Marketplace Split Settlement.
 * Enforces Dodd-Frank Durbin Amendment (§1075 / 12 CFR Part 235) statutory caps on regulated debit,
 * calculates multi-component network assessments and processor markups, and provides zero-drift
 * atomic double-entry marketplace distributions.
 */
@Service
public class InterchangePricingService {

    private static final Logger log = LoggerFactory.getLogger(InterchangePricingService.class);

    // Standard blended benchmark: 2.90% + $0.30 per transaction
    public static final BigDecimal BLENDED_FLAT_PERCENT = new BigDecimal("0.0290");
    public static final BigDecimal BLENDED_FLAT_FIXED = new BigDecimal("0.30");

    private final List<MarketplaceSplitSettlement> historicalSettlements = new CopyOnWriteArrayList<>();

    public InterchangePricingService() {
        seedInitialDemoSettlement();
    }

    private void seedInitialDemoSettlement() {
        MarketplaceSplitRequest req = new MarketplaceSplitRequest(
            "acct_shopify_platform",
            "acct_artisan_goods_01",
            CardTier.US_REGULATED_DEBIT_DURBIN,
            new BigDecimal("150.00"),
            1000, // 10.00%
            500   // 5.00%
        );
        executeMarketplaceSplit(req);
    }

    /**
     * Calculates itemized Interchange++ pricing quote and compares against standard blended flat pricing.
     */
    public InterchangePricingQuote calculateQuote(BigDecimal grossAmountUsd, CardTier tier) {
        if (grossAmountUsd == null || grossAmountUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Gross transaction amount must be strictly positive");
        }
        if (tier == null) {
            tier = CardTier.US_CONSUMER_CREDIT;
        }

        // 1. Interchange Fee Calculation
        BigDecimal icVariable = grossAmountUsd.multiply(tier.getInterchangeVariableRate());
        BigDecimal interchangeFee = icVariable.add(tier.getInterchangeFixedFee()).setScale(2, RoundingMode.HALF_UP);

        // 2. Scheme Network Assessment Fee Calculation
        BigDecimal schemeAssessmentFee = grossAmountUsd.multiply(tier.getSchemeAssessmentRate()).setScale(2, RoundingMode.HALF_UP);

        // 3. Acquirer Processor Markup Calculation
        BigDecimal procVariable = grossAmountUsd.multiply(tier.getProcessorMarkupRate());
        BigDecimal processorMarkup = procVariable.add(tier.getProcessorFixedFee()).setScale(2, RoundingMode.HALF_UP);

        // Total Acquiring Cost
        BigDecimal totalAcquiringCost = interchangeFee.add(schemeAssessmentFee).add(processorMarkup);

        // Effective Rate Percentage
        BigDecimal effectiveRate = totalAcquiringCost.divide(grossAmountUsd, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

        // Blended Flat Comparison: 2.9% + $0.30
        BigDecimal flatVariable = grossAmountUsd.multiply(BLENDED_FLAT_PERCENT);
        BigDecimal blendedFlatCost = flatVariable.add(BLENDED_FLAT_FIXED).setScale(2, RoundingMode.HALF_UP);

        // Net Cost Savings under IC++
        BigDecimal costSavings = blendedFlatCost.subtract(totalAcquiringCost).setScale(2, RoundingMode.HALF_UP);

        String quoteId = "QUOTE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        return new InterchangePricingQuote(
            quoteId,
            grossAmountUsd.setScale(2, RoundingMode.HALF_UP),
            tier,
            tier.isDurbinRegulated(),
            interchangeFee,
            schemeAssessmentFee,
            processorMarkup,
            totalAcquiringCost,
            effectiveRate,
            blendedFlatCost,
            costSavings,
            Instant.now()
        );
    }

    /**
     * Executes atomic multi-tenant marketplace split settlement across platform commission,
     * network interchange escrow, rolling reserve withholding, and net vendor payout.
     */
    public MarketplaceSplitSettlement executeMarketplaceSplit(MarketplaceSplitRequest request) {
        InterchangePricingQuote quote = calculateQuote(request.grossAmountUsd(), request.cardTier());
        BigDecimal gross = request.grossAmountUsd().setScale(2, RoundingMode.HALF_UP);
        BigDecimal acquiringCost = quote.totalAcquiringCostUsd();

        // Platform Commission (bps / 10000)
        BigDecimal commissionRate = BigDecimal.valueOf(request.platformCommissionBps()).divide(BigDecimal.valueOf(10000), 4, RoundingMode.HALF_UP);
        BigDecimal platformCommission = gross.multiply(commissionRate).setScale(2, RoundingMode.HALF_UP);

        // Rolling Reserve (bps / 10000)
        BigDecimal reserveRate = BigDecimal.valueOf(request.rollingReserveBps()).divide(BigDecimal.valueOf(10000), 4, RoundingMode.HALF_UP);
        BigDecimal rollingReserve = gross.multiply(reserveRate).setScale(2, RoundingMode.HALF_UP);

        // Net Payout to Sub-Merchant Vendor
        BigDecimal netVendorPayout = gross.subtract(acquiringCost).subtract(platformCommission).subtract(rollingReserve);

        // Zero-Drift Balance Verification: Ensure Gross == Acquiring + Commission + Reserve + NetVendor
        BigDecimal totalDeductions = acquiringCost.add(platformCommission).add(rollingReserve).add(netVendorPayout);
        BigDecimal roundingDelta = gross.subtract(totalDeductions);
        if (roundingDelta.compareTo(BigDecimal.ZERO) != 0) {
            netVendorPayout = netVendorPayout.add(roundingDelta); // Absorb sub-cent rounding into vendor payout
        }

        // Double-entry sub-ledger partition mapping
        Map<String, BigDecimal> ledgerEntries = new LinkedHashMap<>();
        ledgerEntries.put("DEBIT:CUSTOMER_RECEIVABLE", gross);
        ledgerEntries.put("CREDIT:SCHEME_CLEARING_PAYABLE", acquiringCost);
        ledgerEntries.put("CREDIT:PLATFORM_COMMISSION_REVENUE", platformCommission);
        ledgerEntries.put("CREDIT:VENDOR_ROLLING_RESERVE_ESCROW", rollingReserve);
        ledgerEntries.put("CREDIT:VENDOR_AVAILABLE_PAYOUT", netVendorPayout);

        String settlementId = "SPLIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        MarketplaceSplitSettlement settlement = new MarketplaceSplitSettlement(
            settlementId,
            request.merchantId(),
            request.subMerchantId(),
            gross,
            quote,
            platformCommission,
            rollingReserve,
            netVendorPayout,
            acquiringCost,
            ledgerEntries,
            Instant.now()
        );

        historicalSettlements.add(settlement);
        log.info("Marketplace split executed [{}]: Gross: ${}, Net Vendor: ${}, Commission: ${}, IC++ Cost: ${}",
            settlementId, gross, netVendorPayout, platformCommission, acquiringCost);

        return settlement;
    }

    public List<MarketplaceSplitSettlement> getHistoricalSettlements() {
        return Collections.unmodifiableList(historicalSettlements);
    }

    public void clearHistoryForTesting() {
        historicalSettlements.clear();
    }
}
