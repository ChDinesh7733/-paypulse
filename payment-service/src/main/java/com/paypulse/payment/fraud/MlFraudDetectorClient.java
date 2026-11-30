package com.paypulse.payment.fraud;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * High-performance HTTP Client communicating with the PayPulse Python
 * FastAPI ML Fraud Detector (Isolation Forest) microservice.
 * Employs sub-200ms connection timeouts and graceful fallback.
 */
@Component
@Slf4j
public class MlFraudDetectorClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String mlServiceUrl;

    public MlFraudDetectorClient(
            @Value("${paypulse.fraud.ml-service-url:http://localhost:8091}") String mlServiceUrl,
            ObjectMapper objectMapper) {
        this.mlServiceUrl = mlServiceUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(200))
                .build();
    }

    public Optional<FraudEvaluationResult> evaluateViaMl(
            UUID sourceWalletId, UUID targetWalletId, BigDecimal amount,
            Integer simulatedHour, Integer simulatedTxCount) {

        try {
            String requestJson = objectMapper.writeValueAsString(new MlRequest(
                    UUID.randomUUID().toString(),
                    sourceWalletId != null ? sourceWalletId.toString() : null,
                    targetWalletId != null ? targetWalletId.toString() : null,
                    amount.doubleValue(),
                    simulatedTxCount != null ? simulatedTxCount : 0,
                    simulatedHour
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(mlServiceUrl + "/api/v1/fraud/evaluate"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(300))
                    .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                int riskScore = root.path("risk_score").asInt();
                String riskTier = root.path("risk_tier").asText("LOW");
                boolean isAnomaly = root.path("is_anomaly").asBoolean();
                double latencyMs = root.path("inference_latency_ms").asDouble();

                List<String> anomalyFactors = new ArrayList<>();
                root.path("anomaly_factors").forEach(f -> anomalyFactors.add(f.asText()));

                log.info("[ML_FRAUD_INFERENCE_SUCCESS] Scored tx in {}ms: riskScore={}, tier={}, anomaly={}",
                        latencyMs, riskScore, riskTier, isAnomaly);

                return Optional.of(FraudEvaluationResult.builder()
                        .riskScore(riskScore)
                        .riskTier(riskTier.equals("CRITICAL") ? "HIGH" : (riskTier.equals("ELEVATED") ? "MODERATE" : "LOW"))
                        .requiresManualReview(riskScore >= 70 || isAnomaly)
                        .velocityRiskScore(root.path("features_evaluated").path("velocity_count").asInt() * 10)
                        .amountDeviationScore(amount.compareTo(new BigDecimal("50000")) >= 0 ? 40 : 5)
                        .temporalAnomalyScore(simulatedHour != null && simulatedHour <= 4 ? 20 : 2)
                        .counterpartyRiskScore(targetWalletId != null && targetWalletId.toString().startsWith("0000") ? 15 : 3)
                        .anomalyFactors(anomalyFactors)
                        .evaluatedAt(Instant.now())
                        .build());
            } else {
                log.warn("[ML_FRAUD_SERVICE_HTTP_ERROR] Status code: {}", response.statusCode());
            }
        } catch (Exception ex) {
            log.warn("[ML_FRAUD_SERVICE_OFFLINE] Fallback to in-memory heuristics: {}", ex.getMessage());
        }

        return Optional.empty();
    }

    private record MlRequest(
            String transaction_id,
            String source_wallet_id,
            String target_wallet_id,
            double amount,
            int velocity_count,
            Integer hour_of_day
    ) {}
}
