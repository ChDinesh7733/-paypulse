package com.paypulse.frontier.pqc.service;

import com.paypulse.frontier.pqc.engine.ClassicSignerEngine;
import com.paypulse.frontier.pqc.engine.HybridCompositeSignerEngine;
import com.paypulse.frontier.pqc.engine.PostQuantumSignerEngine;
import com.paypulse.frontier.pqc.model.CompositeKeyPair;
import com.paypulse.frontier.pqc.model.CompositeSignature;
import com.paypulse.frontier.pqc.model.CryptoAlgorithmSuite;
import com.paypulse.frontier.pqc.model.PqcBenchmarkReport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PqcBenchmarkService {

    private final ClassicSignerEngine classicSigner;
    private final PostQuantumSignerEngine pqcSigner;
    private final HybridCompositeSignerEngine hybridSigner;

    public PqcBenchmarkReport runBenchmark(int iterations) {
        int count = iterations > 0 ? Math.min(iterations, 200) : 50;
        log.info("Executing honest PQC crypto agility benchmark ({} iterations)...", count);

        byte[] payload = "BENCHMARK_PAYLOAD_FINANCIAL_SETTLEMENT_2026_NIST_FIPS_204".getBytes(StandardCharsets.UTF_8);

        // 1. Classical (Ed25519)
        long classicKeyGenTotal = 0;
        long classicSignTotal = 0;
        long classicVerifyTotal = 0;

        for (int i = 0; i < count; i++) {
            long t0 = System.nanoTime();
            ClassicSignerEngine.ClassicKeyPair pair = classicSigner.generateKeyPair();
            long t1 = System.nanoTime();
            String sig = classicSigner.sign(pair.getPrivateKeyHex(), payload);
            long t2 = System.nanoTime();
            classicSigner.verify(pair.getPublicKeyHex(), payload, sig);
            long t3 = System.nanoTime();

            classicKeyGenTotal += (t1 - t0);
            classicSignTotal += (t2 - t1);
            classicVerifyTotal += (t3 - t2);
        }

        // 2. Post-Quantum (ML-DSA-65)
        long pqcKeyGenTotal = 0;
        long pqcSignTotal = 0;
        long pqcVerifyTotal = 0;

        for (int i = 0; i < count; i++) {
            long t0 = System.nanoTime();
            PostQuantumSignerEngine.PqcKeyPair pair = pqcSigner.generateKeyPair();
            long t1 = System.nanoTime();
            String sig = pqcSigner.sign(pair.getPrivateKeyHex(), payload);
            long t2 = System.nanoTime();
            pqcSigner.verify(pair.getPublicKeyHex(), payload, sig);
            long t3 = System.nanoTime();

            pqcKeyGenTotal += (t1 - t0);
            pqcSignTotal += (t2 - t1);
            pqcVerifyTotal += (t3 - t2);
        }

        // 3. Hybrid Composite (Ed25519 + ML-DSA-65)
        long hybridKeyGenTotal = 0;
        long hybridSignTotal = 0;
        long hybridVerifyTotal = 0;
        List<Double> hybridTotalLatencies = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            long t0 = System.nanoTime();
            CompositeKeyPair pair = hybridSigner.generateCompositeKeyPair("bench_node_" + i, CryptoAlgorithmSuite.HYBRID_COMPOSITE);
            long t1 = System.nanoTime();
            CompositeSignature sig = hybridSigner.signPayload(pair, payload);
            long t2 = System.nanoTime();
            hybridSigner.verifyComposite(
                    "ref_" + i,
                    pair.getClassicPublicKeyHex(),
                    pair.getPqcPublicKeyHex(),
                    CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                    CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                    payload,
                    sig.getClassicSignatureHex(),
                    sig.getPqcSignatureHex()
            );
            long t3 = System.nanoTime();

            hybridKeyGenTotal += (t1 - t0);
            hybridSignTotal += (t2 - t1);
            hybridVerifyTotal += (t3 - t2);

            double totalCycleMs = (t3 - t0) / 1_000_000.0;
            hybridTotalLatencies.add(totalCycleMs);
        }

        Collections.sort(hybridTotalLatencies);
        double p50 = getPercentile(hybridTotalLatencies, 50.0);
        double p95 = getPercentile(hybridTotalLatencies, 95.0);

        return PqcBenchmarkReport.builder()
                .iterations(count)
                .classicKeyGenAvgMs(toMillisAvg(classicKeyGenTotal, count))
                .classicSignAvgMs(toMillisAvg(classicSignTotal, count))
                .classicVerifyAvgMs(toMillisAvg(classicVerifyTotal, count))
                .pqcKeyGenAvgMs(toMillisAvg(pqcKeyGenTotal, count))
                .pqcSignAvgMs(toMillisAvg(pqcSignTotal, count))
                .pqcVerifyAvgMs(toMillisAvg(pqcVerifyTotal, count))
                .hybridKeyGenAvgMs(toMillisAvg(hybridKeyGenTotal, count))
                .hybridSignAvgMs(toMillisAvg(hybridSignTotal, count))
                .hybridVerifyAvgMs(toMillisAvg(hybridVerifyTotal, count))
                .p50HybridLatencyMs(round(p50))
                .p95HybridLatencyMs(round(p95))
                .benchmarkedAt(Instant.now())
                .honestyNotes("Empirical in-process CPU execution time on host JVM. ML-DSA-65 signing involves lattice polynomial rejection sampling, resulting in higher execution time than Ed25519.")
                .build();
    }

    private double toMillisAvg(long totalNanos, int count) {
        double avg = (totalNanos / (double) count) / 1_000_000.0;
        return round(avg);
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
