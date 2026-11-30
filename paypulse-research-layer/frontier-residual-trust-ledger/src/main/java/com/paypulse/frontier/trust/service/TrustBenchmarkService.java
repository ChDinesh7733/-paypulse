package com.paypulse.frontier.trust.service;

import com.paypulse.frontier.trust.consensus.ByzantineFaultInjector;
import com.paypulse.frontier.trust.model.ConsensusRoundResult;
import com.paypulse.frontier.trust.model.NodeId;
import com.paypulse.frontier.trust.model.TransactionProposal;
import com.paypulse.frontier.trust.model.TrustBenchmarkResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Empirical benchmark service measuring 4-node BFT consensus round latencies
 * under nominal operations and periodic Byzantine fault injection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrustBenchmarkService {

    private final ResidualTrustService trustService;

    public TrustBenchmarkResult runBenchmark(int rounds) {
        if (rounds <= 0) rounds = 50;
        if (rounds > 500) rounds = 500;

        log.info("Starting BFT Consensus Benchmark with {} rounds...", rounds);

        List<Double> latencies = new ArrayList<>(rounds);
        int successCount = 0;
        int byzantineAttacksSurmounted = 0;

        // Warm up JIT compiler
        for (int i = 0; i < 3; i++) {
            trustService.proposeAndCommit(createSyntheticProposal(i));
        }

        for (int i = 0; i < rounds; i++) {
            // Inject periodic Byzantine fault on Node 3 every 10th round
            boolean injectByzantine = (i % 10 == 7);
            if (injectByzantine) {
                trustService.injectFault(NodeId.NODE_3, ByzantineFaultInjector.FaultType.SILENCE_DROP, 1);
            }

            TransactionProposal proposal = createSyntheticProposal(i);
            ConsensusRoundResult result = trustService.proposeAndCommit(proposal);

            if (result.isSuccess()) {
                successCount++;
                latencies.add(result.getRoundLatencyMs());
                if (result.isByzantineFaultEncountered()) {
                    byzantineAttacksSurmounted++;
                }
            }
        }

        if (latencies.isEmpty()) {
            return TrustBenchmarkResult.builder()
                    .totalRounds(rounds)
                    .successfulCommits(0)
                    .honestyNotes("No rounds succeeded.")
                    .build();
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

        TrustBenchmarkResult result = TrustBenchmarkResult.builder()
                .totalRounds(rounds)
                .successfulCommits(successCount)
                .byzantineAttacksSurmounted(byzantineAttacksSurmounted)
                .minLatencyMs(round(min))
                .maxLatencyMs(round(max))
                .avgLatencyMs(round(avg))
                .p50LatencyMs(round(p50))
                .p90LatencyMs(round(p90))
                .p95LatencyMs(round(p95))
                .benchmarkedAt(Instant.now())
                .honestyNotes("Empirical measurement across 4 in-process BFT consortium nodes on local JVM. No simulated or inflated figures.")
                .build();

        log.info("BFT Benchmark complete: rounds={}, p50={}ms, p95={}ms, byzantineSurmounted={}",
                rounds, result.getP50LatencyMs(), result.getP95LatencyMs(), byzantineAttacksSurmounted);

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

    private TransactionProposal createSyntheticProposal(int index) {
        return TransactionProposal.builder()
                .proposalId("tx_bench_bft_" + index + "_" + UUID.randomUUID().toString().substring(0, 8))
                .senderAccountId("acc_bank_payer_" + (index % 10))
                .receiverAccountId("acc_bank_payee_" + (index % 10))
                .currency("INR")
                .amount(new BigDecimal("2500.00"))
                .memo("BFT benchmark sweep iteration " + index)
                .build();
    }
}
