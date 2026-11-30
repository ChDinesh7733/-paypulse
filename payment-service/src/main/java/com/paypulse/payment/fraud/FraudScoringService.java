package com.paypulse.payment.fraud;

import com.paypulse.payment.repository.PaymentOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Staff-Level AI-Heuristic Real-Time Fraud & Anomaly Scoring Engine.
 * Computes multi-dimensional risk vector (0-100) before ledger settlement.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FraudScoringService {

    private final PaymentOrderRepository paymentOrderRepository;
    private final MlFraudDetectorClient mlFraudDetectorClient;

    private static final BigDecimal ELEVATED_THRESHOLD = new BigDecimal("50000");
    private static final BigDecimal EXTREME_THRESHOLD = new BigDecimal("200000");
    private static final int HIGH_RISK_CUTOFF = 75;

    public FraudEvaluationResult evaluate(UUID sourceWalletId, UUID targetWalletId, BigDecimal amount) {
        return evaluate(sourceWalletId, targetWalletId, amount, null, null);
    }

    public FraudEvaluationResult evaluate(UUID sourceWalletId, UUID targetWalletId, BigDecimal amount,
                                          Integer simulatedHour, Integer simulatedTxCount) {
        log.info("Running real-time AI/ML fraud evaluation for wallet [{}] amount [{}] (simHour={}, simCount={})",
                sourceWalletId, amount, simulatedHour, simulatedTxCount);

        // Attempt real-time inference via Python FastAPI Isolation Forest microservice
        var mlResult = mlFraudDetectorClient.evaluateViaMl(
                sourceWalletId, targetWalletId, amount, simulatedHour, simulatedTxCount);
        if (mlResult.isPresent()) {
            return mlResult.get();
        }

        List<String> anomalyFactors = new ArrayList<>();
        int velocityScore = 0;
        int amountScore = 0;
        int temporalScore = 0;
        int counterpartyScore = 0;

        // 1. Transaction Size Deviation Analysis
        if (amount.compareTo(EXTREME_THRESHOLD) >= 0) {
            amountScore = 45;
            anomalyFactors.add(String.format("Extreme amount deviation: %s exceeds outlier ceiling %s", amount, EXTREME_THRESHOLD));
        } else if (amount.compareTo(ELEVATED_THRESHOLD) >= 0) {
            amountScore = 25;
            anomalyFactors.add(String.format("Elevated settlement volume: %s exceeds baseline %s", amount, ELEVATED_THRESHOLD));
        } else {
            amountScore = 5;
        }

        // 2. Velocity Anomaly (Burst Detection)
        long recentTxCount;
        if (simulatedTxCount != null) {
            recentTxCount = simulatedTxCount;
        } else {
            Instant tenMinutesAgo = Instant.now().minus(10, ChronoUnit.MINUTES);
            recentTxCount = paymentOrderRepository.countBySourceWalletIdAndCreatedAtAfter(sourceWalletId, tenMinutesAgo);
        }

        if (recentTxCount >= 5) {
            velocityScore = 40;
            anomalyFactors.add(String.format("Velocity Burst Detected: %d transactions in last 10 minutes", recentTxCount));
        } else if (recentTxCount >= 3) {
            velocityScore = 20;
            anomalyFactors.add(String.format("Accelerated transaction velocity: %d recent settlements", recentTxCount));
        } else {
            velocityScore = 5;
        }

        // 3. Temporal Anomaly Heuristic (Odd-Hours nocturnal activity)
        int hour = (simulatedHour != null) ? simulatedHour : ZonedDateTime.now(ZoneOffset.UTC).getHour();
        if (hour >= 1 && hour <= 4) {
            temporalScore = 20;
            anomalyFactors.add(String.format("Temporal anomaly: Settlement originated during high-risk nocturnal window (UTC %02d:00)", hour));
        } else {
            temporalScore = 2;
        }

        // 4. Counterparty Variance
        if (targetWalletId == null || targetWalletId.toString().startsWith("0000")) {
            counterpartyScore = 15;
            anomalyFactors.add("Unverified counterparty routing node");
        } else {
            counterpartyScore = 3;
        }

        // Aggregate Risk Score clamped to [0, 100]
        int totalScore = Math.min(100, velocityScore + amountScore + temporalScore + counterpartyScore);

        String riskTier;
        if (totalScore >= HIGH_RISK_CUTOFF) {
            riskTier = "HIGH";
        } else if (totalScore >= 35) {
            riskTier = "MODERATE";
        } else {
            riskTier = "LOW";
        }

        boolean requiresManualReview = totalScore >= HIGH_RISK_CUTOFF;

        log.info("Fraud evaluation complete. Risk Score: [{}] Tier: [{}] ManualReview: [{}]",
                totalScore, riskTier, requiresManualReview);

        return FraudEvaluationResult.builder()
                .riskScore(totalScore)
                .riskTier(riskTier)
                .requiresManualReview(requiresManualReview)
                .velocityRiskScore(velocityScore)
                .amountDeviationScore(amountScore)
                .temporalAnomalyScore(temporalScore)
                .counterpartyRiskScore(counterpartyScore)
                .anomalyFactors(anomalyFactors)
                .evaluatedAt(Instant.now())
                .build();
    }
}
