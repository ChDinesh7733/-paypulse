package com.paypulse.research.atomic.controller;

import com.paypulse.research.atomic.model.dto.*;
import com.paypulse.research.atomic.model.entity.ProofEscrowEntity;
import com.paypulse.research.atomic.service.AtomicSettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/escrow")
@RequiredArgsConstructor
@Tag(name = "Proof-Gated Atomic Settlement API", description = "Endpoints for agent escrows, commit-reveal verification, and Groth16 zero-knowledge proof settlement")
public class AtomicSettlementController {

    private final AtomicSettlementService settlementService;

    @PostMapping("/create")
    @Operation(summary = "Create and lock a proof-gated escrow with time-lock expiry and provider commitment")
    public ResponseEntity<EscrowResponseDto> createEscrow(
            @Valid @RequestBody CreateEscrowRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false, defaultValue = "CORR-CREATE-ESCROW") String correlationId
    ) {
        EscrowResponseDto response = settlementService.createEscrow(request, correlationId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/submit-proof")
    @Operation(summary = "Submit output, salt preimage, and Groth16 zk-SNARK proof to atomically release funds to provider")
    public ResponseEntity<SettlementReceiptDto> submitProofAndRelease(
            @Valid @RequestBody SubmitProofRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false, defaultValue = "CORR-SUBMIT-PROOF") String correlationId
    ) {
        SettlementReceiptDto receipt = settlementService.submitProofAndRelease(request, correlationId);
        return ResponseEntity.ok(receipt);
    }

    @PostMapping("/{escrowId}/refund")
    @Operation(summary = "Refund expired escrow funds back to agent if timeout elapsed without valid proof")
    public ResponseEntity<RefundResponseDto> refundExpiredEscrow(
            @PathVariable String escrowId,
            @RequestHeader(value = "X-Correlation-ID", required = false, defaultValue = "CORR-REFUND-ESCROW") String correlationId
    ) {
        RefundResponseDto refund = settlementService.expireAndRefund(escrowId, correlationId);
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/{escrowId}")
    @Operation(summary = "Get escrow details and current state machine status by ID")
    public ResponseEntity<EscrowResponseDto> getEscrowById(@PathVariable String escrowId) {
        return ResponseEntity.ok(settlementService.getEscrowById(escrowId));
    }

    @GetMapping("/audit-summary")
    @Operation(summary = "Get aggregate audit summary of all active, released, and refunded agent escrows")
    public ResponseEntity<EscrowAuditSummaryDto> getAuditSummary() {
        return ResponseEntity.ok(settlementService.getAuditSummary());
    }

    @GetMapping("/list")
    @Operation(summary = "List all escrows in the system")
    public ResponseEntity<List<ProofEscrowEntity>> listEscrows() {
        return ResponseEntity.ok(settlementService.listEscrows());
    }
}
