package com.paypulse.frontier.flowscore.engine;

import com.paypulse.frontier.flowscore.model.CashFlowFeatures;
import com.paypulse.frontier.flowscore.model.CashFlowTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Quantitative Cash-Flow Feature Extractor for transaction streams.
 */
@Slf4j
@Component
public class CashFlowFeatureExtractor {

    public CashFlowFeatures extractFeatures(String userId, List<CashFlowTransaction> transactions) {
        if (transactions == null || transactions.isEmpty()) {
            return CashFlowFeatures.builder()
                    .userId(userId)
                    .transactionCount(0)
                    .totalInflow(BigDecimal.ZERO)
                    .totalOutflow(BigDecimal.ZERO)
                    .netSavings(BigDecimal.ZERO)
                    .savingsRateRatio(0.0)
                    .inflowRegularityScore(0.0)
                    .bufferDays(0.0)
                    .netCashMomentum(0.0)
                    .discretionaryRatio(0.0)
                    .nsfIncidentsCount(0)
                    .build();
        }

        // Sort chronologically
        List<CashFlowTransaction> sorted = transactions.stream()
                .sorted(Comparator.comparing(CashFlowTransaction::getTimestamp))
                .toList();

        BigDecimal totalInflow = BigDecimal.ZERO;
        BigDecimal totalOutflow = BigDecimal.ZERO;
        BigDecimal discretionaryOutflow = BigDecimal.ZERO;
        int nsfCount = 0;
        List<Double> balances = new ArrayList<>();
        List<CashFlowTransaction> inflows = new ArrayList<>();

        for (CashFlowTransaction tx : sorted) {
            BigDecimal amt = tx.getAmount() != null ? tx.getAmount() : BigDecimal.ZERO;
            if ("INFLOW".equalsIgnoreCase(tx.getDirection())) {
                totalInflow = totalInflow.add(amt);
                inflows.add(tx);
            } else {
                totalOutflow = totalOutflow.add(amt);
                if ("DISCRETIONARY".equalsIgnoreCase(tx.getCategory())) {
                    discretionaryOutflow = discretionaryOutflow.add(amt);
                }
            }

            if ("OVERDRAFT_FEE".equalsIgnoreCase(tx.getCategory()) ||
                    (tx.getPostBalance() != null && tx.getPostBalance().compareTo(BigDecimal.ZERO) <= 0)) {
                nsfCount++;
            }

            if (tx.getPostBalance() != null) {
                balances.add(tx.getPostBalance().doubleValue());
            }
        }

        BigDecimal netSavings = totalInflow.subtract(totalOutflow);
        double savingsRate = totalInflow.compareTo(BigDecimal.ZERO) > 0 ?
                netSavings.divide(totalInflow, 4, RoundingMode.HALF_UP).doubleValue() : 0.0;

        // 1. Inflow Regularity Score
        double regularityScore = computeInflowRegularity(inflows);

        // 2. Buffer Days
        double bufferDays = computeBufferDays(balances, sorted, totalOutflow);

        // 3. Net Cash Momentum
        double momentum = computeMomentum(sorted);

        // 4. Discretionary Ratio
        double discretionaryRatio = totalOutflow.compareTo(BigDecimal.ZERO) > 0 ?
                discretionaryOutflow.divide(totalOutflow, 4, RoundingMode.HALF_UP).doubleValue() : 0.0;

        return CashFlowFeatures.builder()
                .userId(userId)
                .transactionCount(sorted.size())
                .totalInflow(totalInflow.setScale(4, RoundingMode.HALF_UP))
                .totalOutflow(totalOutflow.setScale(4, RoundingMode.HALF_UP))
                .netSavings(netSavings.setScale(4, RoundingMode.HALF_UP))
                .savingsRateRatio(round(savingsRate))
                .inflowRegularityScore(round(regularityScore))
                .bufferDays(round(bufferDays))
                .netCashMomentum(round(momentum))
                .discretionaryRatio(round(discretionaryRatio))
                .nsfIncidentsCount(nsfCount)
                .build();
    }

    private double computeInflowRegularity(List<CashFlowTransaction> inflows) {
        if (inflows.size() < 2) {
            return inflows.isEmpty() ? 0.0 : 0.5; // Single inflow is baseline
        }

        List<Long> dayIntervals = new ArrayList<>();
        for (int i = 1; i < inflows.size(); i++) {
            long days = ChronoUnit.DAYS.between(inflows.get(i - 1).getTimestamp(), inflows.get(i).getTimestamp());
            dayIntervals.add(Math.max(1, days));
        }

        double mean = dayIntervals.stream().mapToLong(Long::longValue).average().orElse(1.0);
        double variance = dayIntervals.stream()
                .mapToDouble(d -> Math.pow(d - mean, 2))
                .average().orElse(0.0);
        double stdDev = Math.sqrt(variance);

        double cv = mean > 0 ? (stdDev / mean) : 1.0;
        // Perfect cadence (e.g. exact 14 or 30 days) has CV=0 -> regularity=1.0
        return Math.max(0.1, Math.min(1.0, 1.0 - (cv * 0.5)));
    }

    private double computeBufferDays(List<Double> balances, List<CashFlowTransaction> transactions, BigDecimal totalOutflow) {
        if (balances.isEmpty() || transactions.size() < 2) {
            return 5.0; // Default fallback buffer
        }

        Collections.sort(balances);
        double medianBalance = balances.get(balances.size() / 2);

        long spanDays = ChronoUnit.DAYS.between(
                transactions.get(0).getTimestamp(),
                transactions.get(transactions.size() - 1).getTimestamp()
        );
        spanDays = Math.max(1, spanDays);

        double avgDailyOutflow = totalOutflow.doubleValue() / spanDays;
        if (avgDailyOutflow <= 0.0) {
            return 60.0; // No outflow = healthy buffer
        }

        double buffer = medianBalance / avgDailyOutflow;
        return Math.max(0.0, Math.min(120.0, buffer));
    }

    private double computeMomentum(List<CashFlowTransaction> sorted) {
        if (sorted.size() < 4) {
            return 0.0;
        }

        int mid = sorted.size() / 2;
        List<CashFlowTransaction> firstHalf = sorted.subList(0, mid);
        List<CashFlowTransaction> secondHalf = sorted.subList(mid, sorted.size());

        BigDecimal firstNet = sumNet(firstHalf);
        BigDecimal secondNet = sumNet(secondHalf);

        double diff = secondNet.subtract(firstNet).doubleValue();
        double denom = Math.max(100.0, firstNet.abs().add(secondNet.abs()).doubleValue());

        double momentum = diff / denom;
        return Math.max(-1.0, Math.min(1.0, momentum));
    }

    private BigDecimal sumNet(List<CashFlowTransaction> list) {
        BigDecimal sum = BigDecimal.ZERO;
        for (CashFlowTransaction tx : list) {
            BigDecimal amt = tx.getAmount() != null ? tx.getAmount() : BigDecimal.ZERO;
            if ("INFLOW".equalsIgnoreCase(tx.getDirection())) {
                sum = sum.add(amt);
            } else {
                sum = sum.subtract(amt);
            }
        }
        return sum;
    }

    private double round(double val) {
        return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }
}
