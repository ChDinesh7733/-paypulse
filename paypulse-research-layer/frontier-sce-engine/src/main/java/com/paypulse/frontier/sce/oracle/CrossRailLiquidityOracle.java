package com.paypulse.frontier.sce.oracle;

import com.paypulse.frontier.sce.model.RailType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CrossRailLiquidityOracle {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RailLiquidityMetric {
        private RailType railType;
        private String currency;
        private BigDecimal availableDepth;
        private BigDecimal bidRate;
        private BigDecimal askRate;
        private BigDecimal spreadBps;
        private long averageLatencyMs;
        private long lastUpdatedEpochMs;
        private boolean active;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OraclePriceQuote {
        private String sourceFeed;
        private BigDecimal rate;
        private long timestampEpochMs;
        private String cryptographicSignature;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArbitrationResult {
        private String corridor;
        private BigDecimal arbitratedRate;
        private boolean outlierDetected;
        private List<String> acceptedFeeds;
        private List<String> rejectedFeeds;
        private long sanctionsDatabaseEpoch;
        private long arbitrationTimestamp;
    }

    private final Map<String, RailLiquidityMetric> poolDepths = new ConcurrentHashMap<>();
    private volatile long currentSanctionsDatabaseEpoch = System.currentTimeMillis();

    public CrossRailLiquidityOracle() {
        initializeBaselinePools();
    }

    private void initializeBaselinePools() {
        long now = System.currentTimeMillis();
        // RTGS Institutional - Massive depth, moderate latency
        poolDepths.put("RTGS-USD", new RailLiquidityMetric(RailType.RTGS_INSTITUTIONAL, "USD",
                new BigDecimal("500000000.00"), new BigDecimal("1.0000"), new BigDecimal("1.0001"), new BigDecimal("1.0"), 350, now, true));
        poolDepths.put("RTGS-INR", new RailLiquidityMetric(RailType.RTGS_INSTITUTIONAL, "INR",
                new BigDecimal("40000000000.00"), new BigDecimal("86.2400"), new BigDecimal("86.2550"), new BigDecimal("1.7"), 420, now, true));

        // Fast Payment System (FedNow / UPI) - High speed, retail caps
        poolDepths.put("FPS-USD", new RailLiquidityMetric(RailType.FAST_PAYMENT_SYSTEM, "USD",
                new BigDecimal("25000000.00"), new BigDecimal("1.0000"), new BigDecimal("1.0002"), new BigDecimal("2.0"), 65, now, true));
        poolDepths.put("FPS-INR", new RailLiquidityMetric(RailType.FAST_PAYMENT_SYSTEM, "INR",
                new BigDecimal("2000000000.00"), new BigDecimal("86.2300"), new BigDecimal("86.2500"), new BigDecimal("2.3"), 45, now, true));

        // DLT Programmable CBDC - Atomic deterministic, low spread
        poolDepths.put("DLT-USD", new RailLiquidityMetric(RailType.DLT_PROGRAMMABLE_CBDC, "USD",
                new BigDecimal("100000000.00"), new BigDecimal("1.0000"), new BigDecimal("1.0000"), new BigDecimal("0.5"), 80, now, true));
        poolDepths.put("DLT-EUR", new RailLiquidityMetric(RailType.DLT_PROGRAMMABLE_CBDC, "EUR",
                new BigDecimal("95000000.00"), new BigDecimal("1.0820"), new BigDecimal("1.0825"), new BigDecimal("0.5"), 85, now, true));

        // Bridgeless CLIP Ledger - Cross-border sovereign corridor
        poolDepths.put("CLIP-USD", new RailLiquidityMetric(RailType.BRIDGELESS_CLIP_LEDGER, "USD",
                new BigDecimal("150000000.00"), new BigDecimal("1.0000"), new BigDecimal("1.0003"), new BigDecimal("3.0"), 180, now, true));
        poolDepths.put("CLIP-SGD", new RailLiquidityMetric(RailType.BRIDGELESS_CLIP_LEDGER, "SGD",
                new BigDecimal("120000000.00"), new BigDecimal("1.3410"), new BigDecimal("1.3420"), new BigDecimal("2.5"), 160, now, true));
    }

    public List<RailLiquidityMetric> getAllPools() {
        return new ArrayList<>(poolDepths.values());
    }

    public RailLiquidityMetric getMetric(String key) {
        return poolDepths.get(key);
    }

    public void updateLiquidity(String poolKey, BigDecimal deltaAmount) {
        poolDepths.computeIfPresent(poolKey, (k, metric) -> {
            metric.setAvailableDepth(metric.getAvailableDepth().add(deltaAmount));
            metric.setLastUpdatedEpochMs(System.currentTimeMillis());
            return metric;
        });
    }

    /**
     * Arbitrates pricing across multiple independent oracle feeds using median filtering and outlier rejection.
     * Prevents flash crashes and manipulated rates.
     */
    public ArbitrationResult arbitratePriceFeeds(String corridor, List<OraclePriceQuote> quotes) {
        if (quotes == null || quotes.isEmpty()) {
            // Fallback canonical rate
            BigDecimal fallbackRate = corridor.equalsIgnoreCase("USD-INR") ? new BigDecimal("86.25") : BigDecimal.ONE;
            return ArbitrationResult.builder()
                    .corridor(corridor)
                    .arbitratedRate(fallbackRate)
                    .outlierDetected(false)
                    .acceptedFeeds(List.of("CANONICAL_FALLBACK"))
                    .rejectedFeeds(Collections.emptyList())
                    .sanctionsDatabaseEpoch(currentSanctionsDatabaseEpoch)
                    .arbitrationTimestamp(System.currentTimeMillis())
                    .build();
        }

        // Sort quotes by rate to compute median
        List<OraclePriceQuote> sorted = new ArrayList<>(quotes);
        sorted.sort(Comparator.comparing(OraclePriceQuote::getRate));

        BigDecimal median;
        int size = sorted.size();
        if (size % 2 == 1) {
            median = sorted.get(size / 2).getRate();
        } else {
            median = sorted.get((size / 2) - 1).getRate().add(sorted.get(size / 2).getRate())
                    .divide(new BigDecimal("2"), 4, RoundingMode.HALF_UP);
        }

        // Outlier rejection: threshold is 0.5% (0.005) deviation from median
        BigDecimal maxAllowedDeviation = median.multiply(new BigDecimal("0.005"));
        List<String> accepted = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        BigDecimal sumAccepted = BigDecimal.ZERO;

        for (OraclePriceQuote quote : quotes) {
            BigDecimal diff = quote.getRate().subtract(median).abs();
            if (diff.compareTo(maxAllowedDeviation) <= 0) {
                accepted.add(quote.getSourceFeed());
                sumAccepted = sumAccepted.add(quote.getRate());
            } else {
                rejected.add(quote.getSourceFeed() + "(Diff=" + diff + ")");
            }
        }

        BigDecimal finalRate = accepted.isEmpty() ? median :
                sumAccepted.divide(new BigDecimal(accepted.size()), 4, RoundingMode.HALF_UP);

        return ArbitrationResult.builder()
                .corridor(corridor)
                .arbitratedRate(finalRate)
                .outlierDetected(!rejected.isEmpty())
                .acceptedFeeds(accepted)
                .rejectedFeeds(rejected)
                .sanctionsDatabaseEpoch(currentSanctionsDatabaseEpoch)
                .arbitrationTimestamp(System.currentTimeMillis())
                .build();
    }

    public long getCurrentSanctionsDatabaseEpoch() {
        return currentSanctionsDatabaseEpoch;
    }

    public void bumpSanctionsDatabaseEpoch() {
        this.currentSanctionsDatabaseEpoch = System.currentTimeMillis();
    }
}
