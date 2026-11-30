package com.paypulse.payment.simm;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Institutional Cross-Asset Synthetic Prime Brokerage & ISDA SIMM v2.6 Margin Service.
 * Implements BCBS-IOSCO sensitivity-based Initial Margin, multi-asset correlation netting,
 * and real-time variation margin for Total Return Swaps (TRS) and derivatives.
 */
@Service
public class IsdaSimmPrimeBrokerageService {

    private static final Logger log = LoggerFactory.getLogger(IsdaSimmPrimeBrokerageService.class);

    private final Map<String, SyntheticPositionRecord> positionStore = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> accountCollateralPledged = new ConcurrentHashMap<>();
    private final AtomicLong positionSequence = new AtomicLong(1005L);

    private static final Map<String, String> ACCOUNT_NAMES = Map.of(
            "HEDGE-CITADEL-ALPHA", "Citadel Global Equity Relative Value Fund",
            "HEDGE-MILLENNIUM-MACRO", "Millennium Cross-Asset Macro Master Fund",
            "HEDGE-POINT72-QUANT", "Point72 Multi-Strategy Quantitative Alpha"
    );

    @PostConstruct
    public void init() {
        seedInitialPositions();
    }

    public synchronized void reset() {
        positionStore.clear();
        accountCollateralPledged.clear();
        positionSequence.set(1005L);
        seedInitialPositions();
        log.info("ISDA SIMM Prime Brokerage state successfully reset to initial baseline.");
    }

    private void seedInitialPositions() {
        accountCollateralPledged.put("HEDGE-CITADEL-ALPHA", new BigDecimal("25000000.00"));
        accountCollateralPledged.put("HEDGE-MILLENNIUM-MACRO", new BigDecimal("35000000.00"));
        accountCollateralPledged.put("HEDGE-POINT72-QUANT", new BigDecimal("20000000.00"));

        // Account 1: Citadel Global Equity Relative Value (Long S&P 500 TRS vs Short QQQ Tech Basket)
        positionStore.put("POS-SPX-01", new SyntheticPositionRecord(
                "POS-SPX-01", "HEDGE-CITADEL-ALPHA", ACCOUNT_NAMES.get("HEDGE-CITADEL-ALPHA"),
                SyntheticContractType.TOTAL_RETURN_SWAP_EQUITY, SimmAssetClass.EQUITY,
                "SPX-500-TRS", "LONG",
                new BigDecimal("100000000.00"), new BigDecimal("5000.00"), new BigDecimal("5062.50"),
                new BigDecimal("1250000.00"), // +$1.25M PnL
                new BigDecimal("100000000.00"), // +$100M Delta
                new BigDecimal("450000.00")
        ));

        positionStore.put("POS-QQQ-02", new SyntheticPositionRecord(
                "POS-QQQ-02", "HEDGE-CITADEL-ALPHA", ACCOUNT_NAMES.get("HEDGE-CITADEL-ALPHA"),
                SyntheticContractType.TOTAL_RETURN_SWAP_EQUITY, SimmAssetClass.EQUITY,
                "QQQ-TECH-TRS", "SHORT",
                new BigDecimal("80000000.00"), new BigDecimal("450.00"), new BigDecimal("452.36"),
                new BigDecimal("-420000.00"), // -$420k PnL
                new BigDecimal("-80000000.00"), // -$80M Delta
                new BigDecimal("380000.00")
        ));

        // Account 2: Millennium Cross-Asset Macro (Curve Steepener: Long 10Y SOFR Swap vs Short 2Y SOFR Swap + Long EUR/USD NDF)
        positionStore.put("POS-SOFR10Y-03", new SyntheticPositionRecord(
                "POS-SOFR10Y-03", "HEDGE-MILLENNIUM-MACRO", ACCOUNT_NAMES.get("HEDGE-MILLENNIUM-MACRO"),
                SyntheticContractType.SOFR_INTEREST_RATE_SWAP, SimmAssetClass.INTEREST_RATE,
                "SOFR-10Y-IRS", "LONG",
                new BigDecimal("150000000.00"), new BigDecimal("4.250"), new BigDecimal("4.300"),
                new BigDecimal("750000.00"),
                new BigDecimal("150000000.00"),
                new BigDecimal("210000.00")
        ));

        positionStore.put("POS-SOFR2Y-04", new SyntheticPositionRecord(
                "POS-SOFR2Y-04", "HEDGE-MILLENNIUM-MACRO", ACCOUNT_NAMES.get("HEDGE-MILLENNIUM-MACRO"),
                SyntheticContractType.SOFR_INTEREST_RATE_SWAP, SimmAssetClass.INTEREST_RATE,
                "SOFR-2Y-IRS", "SHORT",
                new BigDecimal("100000000.00"), new BigDecimal("4.800"), new BigDecimal("4.750"),
                new BigDecimal("500000.00"),
                new BigDecimal("-100000000.00"),
                new BigDecimal("120000.00")
        ));

        positionStore.put("POS-EURUSD-05", new SyntheticPositionRecord(
                "POS-EURUSD-05", "HEDGE-MILLENNIUM-MACRO", ACCOUNT_NAMES.get("HEDGE-MILLENNIUM-MACRO"),
                SyntheticContractType.NON_DELIVERABLE_FORWARD_FX, SimmAssetClass.FOREIGN_EXCHANGE,
                "EURUSD-NDF-3M", "LONG",
                new BigDecimal("50000000.00"), new BigDecimal("1.0850"), new BigDecimal("1.0900"),
                new BigDecimal("230000.00"),
                new BigDecimal("50000000.00"),
                new BigDecimal("95000.00")
        ));
    }

    public Collection<SyntheticPositionRecord> getPositions() {
        return positionStore.values();
    }

    public List<SyntheticPositionRecord> getPositionsByAccount(String accountId) {
        return positionStore.values().stream()
                .filter(p -> p.accountId().equalsIgnoreCase(accountId))
                .toList();
    }

    /**
     * Books a new synthetic prime brokerage position.
     */
    public synchronized SyntheticPositionRecord openPosition(OpenSyntheticPositionRequest request) {
        if (request.notionalUsd() == null || request.notionalUsd().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Notional must be strictly positive");
        }

        String id = request.positionId() != null && !request.positionId().isBlank()
                ? request.positionId()
                : "POS-" + positionSequence.incrementAndGet();

        String accountName = ACCOUNT_NAMES.getOrDefault(request.accountId(), request.accountId());
        boolean isLong = "LONG".equalsIgnoreCase(request.direction());
        BigDecimal deltaSign = isLong ? BigDecimal.ONE : new BigDecimal("-1");
        BigDecimal delta = request.notionalUsd().multiply(deltaSign).setScale(2, RoundingMode.HALF_UP);
        BigDecimal vega = request.notionalUsd().multiply(new BigDecimal("0.004")).setScale(2, RoundingMode.HALF_UP);

        SyntheticPositionRecord record = new SyntheticPositionRecord(
                id,
                request.accountId(),
                accountName,
                request.contractType(),
                request.assetClass(),
                request.underlyingTicker(),
                request.direction().toUpperCase(),
                request.notionalUsd().setScale(2, RoundingMode.HALF_UP),
                request.entryPrice().setScale(4, RoundingMode.HALF_UP),
                request.entryPrice().setScale(4, RoundingMode.HALF_UP),
                BigDecimal.ZERO,
                delta,
                vega
        );

        positionStore.put(id, record);
        log.info("Opened synthetic position {} for account {} ({} {})", id, request.accountId(), request.direction(), request.underlyingTicker());
        return record;
    }

    /**
     * Calculates the BCBS-IOSCO ISDA SIMM v2.6 Initial Margin with correlation netting.
     */
    public SimmMarginRequirement calculateSimmMargin(String accountId) {
        List<SyntheticPositionRecord> positions = getPositionsByAccount(accountId);
        String accountName = ACCOUNT_NAMES.getOrDefault(accountId, accountId);
        BigDecimal pledged = accountCollateralPledged.getOrDefault(accountId, BigDecimal.ZERO);

        if (positions.isEmpty()) {
            return new SimmMarginRequirement(
                    accountId, accountName,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, pledged, "HEALTHY"
            );
        }

        BigDecimal grossUnnetted = BigDecimal.ZERO;
        BigDecimal totalUnrealizedPnl = BigDecimal.ZERO;

        // 1. Calculate Weighted Sensitivity WS_i for each position
        List<BigDecimal> weightedSensitivities = new ArrayList<>();
        for (SyntheticPositionRecord p : positions) {
            BigDecimal rw = p.assetClass().getRegulatoryRiskWeight();
            BigDecimal ws = p.deltaSensitivityUsd().multiply(rw);
            weightedSensitivities.add(ws);
            grossUnnetted = grossUnnetted.add(ws.abs());
            totalUnrealizedPnl = totalUnrealizedPnl.add(p.unrealizedPnlUsd());
        }

        // 2. ISDA SIMM Aggregation: K = sqrt( sum_i sum_j rho_ij * WS_i * WS_j )
        BigDecimal variance = BigDecimal.ZERO;
        int n = positions.size();

        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                BigDecimal rho = getCorrelation(positions.get(i).assetClass(), positions.get(j).assetClass());
                if (i == j) {
                    rho = BigDecimal.ONE;
                }
                BigDecimal term = rho.multiply(weightedSensitivities.get(i)).multiply(weightedSensitivities.get(j));
                variance = variance.add(term);
            }
        }

        if (variance.compareTo(BigDecimal.ZERO) < 0) {
            variance = BigDecimal.ZERO;
        }

        double kDouble = Math.sqrt(variance.doubleValue());
        BigDecimal simmNetIm = BigDecimal.valueOf(kDouble).setScale(2, RoundingMode.HALF_UP);

        grossUnnetted = grossUnnetted.setScale(2, RoundingMode.HALF_UP);
        BigDecimal nettingBenefit = grossUnnetted.subtract(simmNetIm).max(BigDecimal.ZERO);
        BigDecimal nettingDiscount = grossUnnetted.compareTo(BigDecimal.ZERO) > 0
                ? nettingBenefit.divide(grossUnnetted, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 3. Variation Margin = max(0, -unrealizedPnl)
        BigDecimal variationMargin = totalUnrealizedPnl.compareTo(BigDecimal.ZERO) < 0
                ? totalUnrealizedPnl.abs().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal totalRequirement = simmNetIm.add(variationMargin).setScale(2, RoundingMode.HALF_UP);

        // 4. Margin Health Status
        String healthStatus;
        if (pledged.compareTo(totalRequirement) >= 0) {
            healthStatus = "HEALTHY";
        } else if (pledged.compareTo(totalRequirement.multiply(new BigDecimal("0.85"))) >= 0) {
            healthStatus = "WARNING_MARGIN_CALL";
        } else {
            healthStatus = "CRITICAL_DEFICIT";
        }

        return new SimmMarginRequirement(
                accountId,
                accountName,
                grossUnnetted,
                simmNetIm,
                nettingBenefit,
                nettingDiscount,
                variationMargin,
                totalRequirement,
                pledged,
                healthStatus
        );
    }

    /**
     * Regulatory Correlation Matrix between asset classes (BCBS-IOSCO ISDA SIMM v2.6).
     */
    private BigDecimal getCorrelation(SimmAssetClass a, SimmAssetClass b) {
        if (a == b) {
            return a.getIntraClassCorrelation();
        }
        // Cross-asset correlations
        if ((a == SimmAssetClass.INTEREST_RATE && b == SimmAssetClass.FOREIGN_EXCHANGE) ||
            (b == SimmAssetClass.INTEREST_RATE && a == SimmAssetClass.FOREIGN_EXCHANGE)) {
            return new BigDecimal("0.30");
        }
        if ((a == SimmAssetClass.EQUITY && b == SimmAssetClass.FOREIGN_EXCHANGE) ||
            (b == SimmAssetClass.EQUITY && a == SimmAssetClass.FOREIGN_EXCHANGE)) {
            return new BigDecimal("0.25");
        }
        if ((a == SimmAssetClass.INTEREST_RATE && b == SimmAssetClass.EQUITY) ||
            (b == SimmAssetClass.INTEREST_RATE && a == SimmAssetClass.EQUITY)) {
            return new BigDecimal("0.20");
        }
        return new BigDecimal("0.15");
    }

    /**
     * Mark-to-Market revaluation price shock across active synthetic positions.
     */
    public synchronized List<SyntheticPositionRecord> applyPriceShock(String ticker, BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price must be strictly positive");
        }

        List<SyntheticPositionRecord> updatedList = new ArrayList<>();

        for (SyntheticPositionRecord pos : positionStore.values()) {
            if (pos.underlyingTicker().equalsIgnoreCase(ticker)) {
                BigDecimal priceReturn = newPrice.subtract(pos.entryPrice()).divide(pos.entryPrice(), 8, RoundingMode.HALF_UP);
                BigDecimal pnl = "LONG".equalsIgnoreCase(pos.direction())
                        ? pos.notionalUsd().multiply(priceReturn).setScale(2, RoundingMode.HALF_UP)
                        : pos.notionalUsd().multiply(priceReturn.negate()).setScale(2, RoundingMode.HALF_UP);

                SyntheticPositionRecord updated = new SyntheticPositionRecord(
                        pos.positionId(), pos.accountId(), pos.accountName(),
                        pos.contractType(), pos.assetClass(), pos.underlyingTicker(),
                        pos.direction(), pos.notionalUsd(), pos.entryPrice(),
                        newPrice.setScale(4, RoundingMode.HALF_UP),
                        pnl, pos.deltaSensitivityUsd(), pos.vegaSensitivityUsd()
                );
                positionStore.put(pos.positionId(), updated);
                updatedList.add(updated);
            }
        }
        return updatedList;
    }

    public Map<String, Object> getPrimeStats() {
        BigDecimal totalNotional = BigDecimal.ZERO;
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalSimmNet = BigDecimal.ZERO;
        Set<String> accounts = new HashSet<>();

        for (SyntheticPositionRecord pos : positionStore.values()) {
            totalNotional = totalNotional.add(pos.notionalUsd());
            accounts.add(pos.accountId());
        }

        for (String acc : accounts) {
            SimmMarginRequirement req = calculateSimmMargin(acc);
            totalGross = totalGross.add(req.grossUnnettedMarginUsd());
            totalSimmNet = totalSimmNet.add(req.simmNetInitialMarginUsd());
        }

        BigDecimal totalBenefit = totalGross.subtract(totalSimmNet).max(BigDecimal.ZERO);
        BigDecimal avgDiscount = totalGross.compareTo(BigDecimal.ZERO) > 0
                ? totalBenefit.divide(totalGross, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalSyntheticNotionalUsd", totalNotional);
        stats.put("totalGrossMarginUsd", totalGross);
        stats.put("totalSimmNetInitialMarginUsd", totalSimmNet);
        stats.put("totalNettingBenefitUsd", totalBenefit);
        stats.put("overallNettingDiscountPercent", avgDiscount);
        stats.put("activeHedgeFundsCount", accounts.size());
        stats.put("totalPositionsCount", positionStore.size());
        return stats;
    }
}
