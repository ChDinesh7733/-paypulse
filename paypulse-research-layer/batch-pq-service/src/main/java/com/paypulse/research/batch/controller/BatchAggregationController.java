package com.paypulse.research.batch.controller;

import com.paypulse.research.batch.model.dto.*;
import com.paypulse.research.batch.service.BatchAggregationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/batch")
@RequiredArgsConstructor
@Tag(name = "Batch Aggregation & Post-Quantum Signatures", description = "Merkle tree batching with NIST FIPS 204 ML-DSA-65 post-quantum lattice signatures")
public class BatchAggregationController {

    private final BatchAggregationService batchService;

    @PostMapping("/create-and-sign")
    @Operation(summary = "Batch payments, compute Merkle root, sign with ML-DSA-65, and dispatch to mock rail via Outbox")
    public ResponseEntity<BatchDetailsResponse> createAndSignBatch(@Valid @RequestBody CreateBatchRequest request) {
        BatchDetailsResponse response = batchService.createBatchAndSign(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{batchId}")
    @Operation(summary = "Get batch details, Merkle root, and Post-Quantum signature")
    public ResponseEntity<BatchDetailsResponse> getBatch(@PathVariable String batchId) {
        return ResponseEntity.ok(batchService.getBatch(batchId));
    }

    @GetMapping("/{batchId}/proof/{paymentId}")
    @Operation(summary = "Generate a Merkle inclusion proof for a specific payment in the batch")
    public ResponseEntity<InclusionProofResponse> getInclusionProof(
            @PathVariable String batchId,
            @PathVariable String paymentId
    ) {
        return ResponseEntity.ok(batchService.generateInclusionProof(batchId, paymentId));
    }

    @PostMapping("/verify-inclusion")
    @Operation(summary = "Verify payment inclusion in Merkle root and verify authority ML-DSA-65 signature")
    public ResponseEntity<VerifyPaymentInclusionResponse> verifyPaymentInclusion(
            @Valid @RequestBody VerifyPaymentInclusionRequest request
    ) {
        return ResponseEntity.ok(batchService.verifyPaymentInclusion(request));
    }

    @GetMapping("/audit-summary")
    @Operation(summary = "Get aggregate statistics on batches, volumes, and cryptographic bandwidth savings")
    public ResponseEntity<BatchAuditSummaryDto> getAuditSummary() {
        return ResponseEntity.ok(batchService.getAuditSummary());
    }

    @GetMapping("/authority-key")
    @Operation(summary = "Retrieve settlement authority ML-DSA-65 public key")
    public ResponseEntity<Map<String, Object>> getAuthorityPublicKey() {
        var keyPair = batchService.getAuthorityKeyPair();
        return ResponseEntity.ok(Map.of(
                "algorithm", "ML_DSA_65_FIPS_204",
                "standard", "NIST FIPS 204 (CRYSTALS-Dilithium3)",
                "publicKeyHex", keyPair.publicKeyHex(),
                "publicKeyBytesLength", keyPair.publicKeyBytes(),
                "signatureBytesLength", BatchAggregationService.ML_DSA_65_SIGNATURE_BYTES
        ));
    }
}
