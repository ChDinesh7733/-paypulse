package com.paypulse.research.tla.controller;

import com.paypulse.research.tla.model.dto.*;
import com.paypulse.research.tla.model.entity.PaymentLifecycleEntity;
import com.paypulse.research.tla.service.PaymentLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tla")
@RequiredArgsConstructor
@Tag(name = "TLA+ Conformance & Formal Methods API", description = "Endpoints for verified payment state machine transitions, audit history, and the 10 Seeded Bugs conformance harness")
public class PaymentLifecycleController {

    private final PaymentLifecycleService lifecycleService;

    @PostMapping("/payments/create")
    @Operation(summary = "Create a new payment in INIT state with formal TLA+ boundary tracking")
    public ResponseEntity<PaymentLifecycleResponse> createPayment(
            @Valid @RequestBody CreatePaymentRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false, defaultValue = "CORR-TLA-CREATE") String correlationId
    ) {
        return ResponseEntity.ok(lifecycleService.createPayment(request, correlationId));
    }

    @PostMapping("/payments/{paymentId}/transition")
    @Operation(summary = "Execute state transition with real-time TLA+ safety invariant validation")
    public ResponseEntity<PaymentLifecycleResponse> transitionPayment(
            @PathVariable String paymentId,
            @Valid @RequestBody TransitionRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false, defaultValue = "CORR-TLA-TRANS") String correlationId
    ) {
        return ResponseEntity.ok(lifecycleService.transitionPayment(paymentId, request, correlationId));
    }

    @GetMapping("/payments/{paymentId}")
    @Operation(summary = "Get current state machine state and attributes for a payment")
    public ResponseEntity<PaymentLifecycleResponse> getPaymentById(@PathVariable String paymentId) {
        return ResponseEntity.ok(lifecycleService.getPaymentById(paymentId));
    }

    @GetMapping("/payments/{paymentId}/transitions")
    @Operation(summary = "Get historical audit log of all transitions and invariant checks for a payment")
    public ResponseEntity<List<TransitionAuditDto>> getTransitions(@PathVariable String paymentId) {
        return ResponseEntity.ok(lifecycleService.getTransitions(paymentId));
    }

    @GetMapping("/payments/list")
    @Operation(summary = "List all payments in the system")
    public ResponseEntity<List<PaymentLifecycleEntity>> listPayments() {
        return ResponseEntity.ok(lifecycleService.listPayments());
    }

    @PostMapping("/conformance/run-verification")
    @Operation(summary = "Execute full conformance verification against all 10 Seeded Bugs and generate report")
    public ResponseEntity<TlaVerificationReportDto> runConformanceVerification() {
        return ResponseEntity.ok(lifecycleService.runConformanceVerification());
    }
}
