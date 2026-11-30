package com.paypulse.frontier.graph.service;

import com.paypulse.frontier.graph.model.FraudRingVerdict;
import com.paypulse.frontier.graph.model.GraphBenchmarkResult;
import com.paypulse.frontier.graph.model.StreamingPaymentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Empirical benchmark measuring in-stream cycle detection latency and throughput.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GraphBenchmarkService {

    private final GraphFraudService fraudService;

    public GraphBenchmarkResult runBenchmark(int eventCount) {
        if (eventCount <= 0) eventCount = 100;
        if (eventCount > 1000) eventCount = 1000;

        log.info("Starting Graph Fraud Benchmark with {} streaming events...", eventCount);

        List<Double> latencies = new ArrayList<>(eventCount);
        int ringsDetected = 0;

        // Warmup
        for (int i = 0; i < 5; i++) {
            fraudService.evaluateStreamPayment(StreamingPaymentEvent.builder()
                    .transactionId("tx_warmup_" + i)
                    .sourceAccountId("acc_warmup_src_" + i)
                    .targetAccountId("acc_warmup_dst_" + i)
                    .currency("INR")
                    .amount(new BigDecimal("1000.00"))
                    .build());
        }

        for (int i = 0; i < eventCount; i++) {
            boolean injectCycle = (i % 10 == 9);

            String src = "acc_bench_node_" + (i % 50);
            String dst = "acc_bench_node_" + ((i + 1) % 50);

            if (injectCycle) {
                // Loop back to origin to close a cycle
                dst = "acc_bench_node_" + Math.max(0, (i - 3) % 50);
            }

            StreamingPaymentEvent event = StreamingPaymentEvent.builder()
                    .transactionId("tx_bench_graph_" + i + "_" + UUID.randomUUID().toString().substring(0, 6))
                    .sourceAccountId(src)
                    .targetAccountId(dst)
                    .currency("INR")
                    .amount(new BigDecimal("2500.00"))
                    .build();

            FraudRingVerdict verdict = fraudService.evaluateStreamPayment(event);

            latencies.add(verdict.getEvaluationLatencyMs());
            if (verdict.isRingDetected()) {
                ringsDetected++;
            }
        }

        Collections.sort(latencies);

        double min = latencies.get(0);
        double max = latencies.get(latencies.size() - 1);
        double sum = 0.0;
        for (double d : latencies) sum += d;
        double avg = sum / latencies.size();

        double p50 = getPercentile(latencies, 50.0);
        double p90 = getPercentile(latencies, 90.0);
        double p95 = getPercentile(latencies, 95.0);

        GraphBenchmarkResult result = GraphBenchmarkResult.builder()
                .totalEventsProcessed(eventCount)
                .ringsDetected(ringsDetected)
                .minLatencyMs(round(min))
                .maxLatencyMs(round(max))
                .avgLatencyMs(round(avg))
                .p50LatencyMs(round(p50))
                .p90LatencyMs(round(p90))
                .p95LatencyMs(round(p95))
                .benchmarkedAt(Instant.now())
                .honestyNotes("Empirical latency across in-memory sliding-window transaction graph on local JVM. No simulated or inflated figures.")
                .build();

        log.info("Graph Fraud Benchmark complete: events={}, p50={}ms, p95={}ms, ringsDetected={}",
                eventCount, result.getP50LatencyMs(), result.getP95LatencyMs(), ringsDetected);

        return result;
    }

    private double getPercentile(List<Double> sorted, double percentile) {
        if (sorted.isEmpty()) return 0.0;
        int index = (int) Math.ceil((percentile / 100.0) * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    private double round(double val) {
        return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }
}
