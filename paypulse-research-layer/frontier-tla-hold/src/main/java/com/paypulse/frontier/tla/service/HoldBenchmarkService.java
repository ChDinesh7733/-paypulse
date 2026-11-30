package com.paypulse.frontier.tla.service;

import com.paypulse.frontier.tla.engine.MachineCheckedHoldStateMachine;
import com.paypulse.frontier.tla.model.FormalHold;
import com.paypulse.frontier.tla.model.HoldBenchmarkResult;
import com.paypulse.frontier.tla.model.HoldState;
import com.paypulse.frontier.tla.model.HoldTransitionAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HoldBenchmarkService {

    private final MachineCheckedHoldStateMachine stateMachine;

    public HoldBenchmarkResult runBenchmark(int iterations) {
        int count = iterations > 0 ? Math.min(iterations, 1000) : 100;
        List<Double> latencies = new ArrayList<>(count);

        log.info("Executing TLA+ hold transition benchmark with {} iterations...", count);

        for (int i = 0; i < count; i++) {
            FormalHold hold = FormalHold.builder()
                    .holdId("bench_hold_" + i)
                    .accountId("bench_acc_" + i)
                    .merchantId("bench_merch")
                    .currency("USD")
                    .authorizedAmount(new BigDecimal("100.0000"))
                    .capturedAmount(BigDecimal.ZERO)
                    .remainingEscrowAmount(new BigDecimal("100.0000"))
                    .initialCustomerBalance(new BigDecimal("500.0000"))
                    .availableCustomerBalance(new BigDecimal("400.0000"))
                    .state(HoldState.AUTHORIZED)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            long t0 = System.nanoTime();
            // Alternate between partial capture then final capture, or direct release
            if (i % 2 == 0) {
                stateMachine.transition(hold, HoldTransitionAction.CAPTURE_PARTIAL, new BigDecimal("40.0000"));
                stateMachine.transition(hold, HoldTransitionAction.CAPTURE_FINAL, new BigDecimal("50.0000"));
            } else {
                stateMachine.transition(hold, HoldTransitionAction.RELEASE, new BigDecimal("100.0000"));
            }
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

        return HoldBenchmarkResult.builder()
                .totalTransitions(count)
                .p50LatencyMs(round(p50))
                .p90LatencyMs(round(p90))
                .p95LatencyMs(round(p95))
                .minLatencyMs(round(min))
                .maxLatencyMs(round(max))
                .avgLatencyMs(round(avg))
                .benchmarkedAt(Instant.now())
                .honestyNotes("Real measured in-process JVM execution time for machine-checked invariant guards (BalancePreservation, NoOverCapture, TerminalIntegrity). Excludes external DB I/O and network latency.")
                .build();
    }

    private double getPercentile(List<Double> sortedList, double percentile) {
        if (sortedList.isEmpty()) return 0.0;
        int index = (int) Math.ceil((percentile / 100.0) * sortedList.size()) - 1;
        return sortedList.get(Math.max(0, Math.min(index, sortedList.size() - 1)));
    }

    private double round(double val) {
        return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }
}
