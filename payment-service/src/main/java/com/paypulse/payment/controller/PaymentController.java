package com.paypulse.payment.controller;

import com.paypulse.common.dto.ApiResponse;
import com.paypulse.common.dto.PaymentInitiateRequest;
import com.paypulse.common.dto.PaymentInitiateResponse;
import com.paypulse.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.paypulse.payment.fraud.FraudEvaluationRequest;
import com.paypulse.payment.fraud.FraudEvaluationResult;
import com.paypulse.payment.fraud.FraudScoringService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment & Settlement Controller", description = "Endpoints for initiating idempotent payments and monitoring saga settlements")
public class PaymentController {

    private final PaymentService paymentService;
    private final FraudScoringService fraudScoringService;

    @PostMapping("/fraud-eval")
    @Operation(summary = "Real-time AI Fraud Evaluation", description = "Evaluates transaction risk vectors (velocity, amount, temporal, counterparty)")
    public ResponseEntity<ApiResponse<FraudEvaluationResult>> evaluateFraud(
            @RequestBody FraudEvaluationRequest request) {
        UUID src = request.sourceWalletId() != null ? request.sourceWalletId() : UUID.randomUUID();
        UUID tgt = request.targetWalletId() != null ? request.targetWalletId() : UUID.randomUUID();
        BigDecimal amt = request.amount() != null ? request.amount() : BigDecimal.ZERO;

        FraudEvaluationResult result = fraudScoringService.evaluate(src, tgt, amt, request.simulatedHour(), request.simulatedTxCount());
        return ResponseEntity.ok(ApiResponse.success(result, "Fraud evaluation completed successfully"));
    }

    @PostMapping
    @Operation(summary = "Initiate payment", description = "Executes an idempotent distributed payment with Saga orchestrator and Kafka event streaming")
    public ResponseEntity<ApiResponse<PaymentInitiateResponse>> initiatePayment(
            @Parameter(description = "Unique client-generated idempotency key")
            @RequestHeader(value = "Idempotency-Key", required = false) String headerKey,
            @Valid @RequestBody PaymentInitiateRequest request) {

        String key = (headerKey != null && !headerKey.isBlank()) ? headerKey : request.idempotencyKey();
        PaymentInitiateResponse response = paymentService.initiatePayment(key, request);

        HttpStatus status = response.status().name().equals("COMPLETED") ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(ApiResponse.success(response, response.message()));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment details", description = "Fetches payment order details by payment ID")
    public ResponseEntity<ApiResponse<PaymentInitiateResponse>> getPayment(
            @Parameter(description = "Payment Order UUID") @PathVariable UUID paymentId) {
        PaymentInitiateResponse response = paymentService.getPayment(paymentId);
        return ResponseEntity.ok(ApiResponse.success(response, "Payment details retrieved successfully"));
    }

    @GetMapping("/by-idempotency/{idempotencyKey}")
    @Operation(summary = "Get payment by idempotency key", description = "Finds payment status using the client idempotency token")
    public ResponseEntity<ApiResponse<PaymentInitiateResponse>> getPaymentByIdempotency(
            @Parameter(description = "Idempotency Key") @PathVariable String idempotencyKey) {
        PaymentInitiateResponse response = paymentService.getPaymentByIdempotencyKey(idempotencyKey);
        return ResponseEntity.ok(ApiResponse.success(response, "Payment details retrieved successfully"));
    }
}
