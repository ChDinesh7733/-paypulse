package com.paypulse.frontier.flowscore.service;

import com.paypulse.frontier.flowscore.engine.CashFlowFeatureExtractor;
import com.paypulse.frontier.flowscore.engine.FlowScoreScoringModel;
import com.paypulse.frontier.flowscore.engine.UnderwritingDecisionEngine;
import com.paypulse.frontier.flowscore.model.CashFlowFeatures;
import com.paypulse.frontier.flowscore.model.CashFlowTransaction;
import com.paypulse.frontier.flowscore.model.FlowScoreBenchmarkResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlowScoreBenchmarkService {

    private final CashFlowFeatureExtractor featureExtractor;
    private final FlowScoreScoringModel scoringModel;
    private final UnderwritingDecisionEngine decisionEngine;

    public FlowScoreBenchmarkResult runBenchmark(int iterations) {
        int count = iterations > 0 ? Math.min(iterations, 500) : 50;
        log.info("Executing FlowScore cash-flow underwriting benchmark ({} iterations)...", count);

        List<Double> latencies = new ArrayList<>(count);
        int totalTx = 0;
        Instant now = Instant.now();

        for (int i = 0; i < count; i++) {
            // Generate synthetic 30-transaction profile
            List<CashFlowTransaction> txs = new ArrayList<>(30);
            BigDecimal currentBal = new BigDecimal("2500.00");

            for (int t = 0; t < 30; t++) {
                boolean isInflow = (t % 3 == 0);
                BigDecimal amt = isInflow ? new BigDecimal("1200.00") : new BigDecimal("150.00");
                currentBal = isInflow ? currentBal.add(amt) : currentBal.subtract(amt);

                txs.add(CashFlowTransaction.builder()
                        .transactionId("bench_tx_" + i + "_" + t)
                        .userId("bench_user_" + i)
                        .direction(isInflow ? "INFLOW" : "OUTFLOW")
                        .amount(amt)
                        .category(isInflow ? "CLIENT_PAYMENT" : (t % 5 == 0 ? "DISCRETIONARY" : "LIVING"))
                        .postBalance(currentBal)
                        .timestamp(now.minus(30 - t, ChronoUnit.DAYS))
                        .build());
            }
            totalTx += txs.size();

            long t0 = System.nanoTime();
            CashFlowFeatures features = featureExtractor.extractFeatures("bench_user_" + i, txs);
            FlowScoreScoringModel.ScoreResult scoreResult = scoringModel.calculateScore(features);
            decisionEngine.evaluateDecision(scoreResult, features);
            long t1 = System.nanoTime();

            double ms = (t1 - t0) / 1_000_000.0;
            latencies.add(ms);
        }

        Collections.sort(latencies);
        double p50 = getPercentile(latencies, 50.0);
        double p90 = getPercentile(latencies, 90.0);
        double p95 = getPercentile(latencies, 95.0);
        double min = latencies.get(0);
        double max = latencies.get(latencies.size() - 1);
        double avg = latencies.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        return FlowScoreBenchmarkResult.builder()
                .totalProfilesEvaluated(count)
                .totalTransactionsProcessed(totalTx)
                .p50LatencyMs(round(p50))
                .p90LatencyMs(round(p90))
                .p95LatencyMs(round(p95))
                .minLatencyMs(round(min))
                .maxLatencyMs(round(max))
                .avgLatencyMs(round(avg))
                .benchmarkedAt(Instant.now())
                .honestyNotes("Empirical in-process CPU execution time for full feature engineering, variance calculations, mathematical scoring, and credit line determination across 30 transactions per profile. Excludes network I/O.")
                .build();
    }

    private double getPercentile(List<Double> sorted, double percentile) {
        if (sorted.isEmpty()) return 0.0;
        int idx = (int) Math.ceil((percentile / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }

    private double round(double v) {
        return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }
}
