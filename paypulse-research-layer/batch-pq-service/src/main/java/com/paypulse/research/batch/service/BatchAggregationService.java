package com.paypulse.research.batch.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.research.batch.config.CorrelationIdFilter;
import com.paypulse.research.batch.crypto.MerkleBatchTree;
import com.paypulse.research.batch.crypto.MerkleInclusionProof;
import com.paypulse.research.batch.crypto.PostQuantumSignerEngine;
import com.paypulse.research.batch.exception.BatchNotFoundException;
import com.paypulse.research.batch.exception.InvalidMerkleProofException;
import com.paypulse.research.batch.exception.InvalidPostQuantumSignatureException;
import com.paypulse.research.batch.mock.MockRailDispatcher;
import com.paypulse.research.batch.model.dto.*;
import com.paypulse.research.batch.model.entity.BatchedPaymentEntity;
import com.paypulse.research.batch.model.entity.OutboxEventEntity;
import com.paypulse.research.batch.model.entity.PaymentBatchEntity;
import com.paypulse.research.batch.model.enums.BatchStatus;
import com.paypulse.research.batch.model.enums.OutboxStatus;
import com.paypulse.research.batch.repository.BatchedPaymentRepository;
import com.paypulse.research.batch.repository.OutboxEventRepository;
import com.paypulse.research.batch.repository.PaymentBatchRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.util.encoders.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class BatchAggregationService {

    private static final Logger log = LoggerFactory.getLogger(BatchAggregationService.class);
    public static final int ML_DSA_65_SIGNATURE_BYTES = 3309;

    private final PostQuantumSignerEngine pqSignerEngine;
    private final MerkleBatchTree merkleTree;
    private final PaymentBatchRepository batchRepository;
    private final BatchedPaymentRepository paymentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final MockRailDispatcher mockRailDispatcher;
    private final ObjectMapper objectMapper;

    private PostQuantumSignerEngine.PqKeyPair authorityKeyPair;

    @PostConstruct
    public void initAuthorityKeys() {
        log.info("[ML_DSA_65_INIT] Initializing default settlement authority post-quantum ML-DSA-65 keypair...");
        this.authorityKeyPair = pqSignerEngine.generateKeyPair();
        log.info("[ML_DSA_65_INIT] Settlement authority keypair ready. Authority PubKey (first 32 hex chars): {}...",
                this.authorityKeyPair.publicKeyHex().substring(0, 32));
    }

    public PostQuantumSignerEngine.PqKeyPair getAuthorityKeyPair() {
        return this.authorityKeyPair;
    }

    @Transactional
    public BatchDetailsResponse createBatchAndSign(CreateBatchRequest request) {
        if (request.getPayments() == null || request.getPayments().isEmpty()) {
            throw new IllegalArgumentException("Cannot create an empty payment batch");
        }

        String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        String batchId = "BATCH-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        long nextSeq = batchRepository.findTopByOrderByBatchSeqDesc()
                .map(b -> b.getBatchSeq() + 1)
                .orElse(1L);

        List<PaymentItemDto> items = request.getPayments();
        int count = items.size();
        BigDecimal totalVolume = BigDecimal.ZERO;

        List<String> leafHashes = new ArrayList<>(count);
        List<BatchedPaymentEntity> paymentEntities = new ArrayList<>(count);
        long now = Instant.now().toEpochMilli();

        for (int i = 0; i < count; i++) {
            PaymentItemDto item = items.get(i);
            String paymentId = (item.getPaymentId() != null && !item.getPaymentId().isBlank())
                    ? item.getPaymentId()
                    : "PAY-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

            totalVolume = totalVolume.add(item.getAmountUsd());

            String leafHash = merkleTree.computeLeafHash(
                    paymentId,
                    item.getDebtorAccount(),
                    item.getCreditorAccount(),
                    item.getAmountUsd(),
                    request.getRail().name()
            );

            leafHashes.add(leafHash);

            paymentEntities.add(BatchedPaymentEntity.builder()
                    .paymentId(paymentId)
                    .batchId(batchId)
                    .leafIndex(i)
                    .leafHash(leafHash)
                    .debtorAccount(item.getDebtorAccount())
                    .creditorAccount(item.getCreditorAccount())
                    .amountUsd(item.getAmountUsd())
                    .rail(request.getRail())
                    .createdEpochMs(now)
                    .build());
        }

        // 1. Build Merkle tree over all payment leaves
        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leafHashes);
        String merkleRootHex = tree.merkleRoot();
        byte[] merkleRootBytes = Hex.decode(merkleRootHex);

        // 2. Sign Merkle root with ML-DSA-65 post-quantum signature
        String signingPrivKey = (request.getPrivateKeyHex() != null && !request.getPrivateKeyHex().isBlank())
                ? request.getPrivateKeyHex()
                : authorityKeyPair.privateKeyHex();

        String pubKeyHex = (request.getPrivateKeyHex() != null && !request.getPrivateKeyHex().isBlank())
                ? "CUSTOM_KEY_PROVIDED"
                : authorityKeyPair.publicKeyHex();

        String pqSignatureHex = pqSignerEngine.sign(signingPrivKey, merkleRootBytes);

        // 3. Persist Batch Entity
        PaymentBatchEntity batchEntity = PaymentBatchEntity.builder()
                .batchId(batchId)
                .batchSeq(nextSeq)
                .paymentCount(count)
                .totalVolumeUsd(totalVolume)
                .merkleRootHex(merkleRootHex)
                .pqSignatureHex(pqSignatureHex)
                .authorityPublicKeyHex(pubKeyHex)
                .pqAlgorithm(PostQuantumSignerEngine.ALGORITHM_NAME)
                .status(BatchStatus.SIGNED)
                .createdEpochMs(now)
                .rail(request.getRail())
                .correlationId(correlationId)
                .build();

        batchRepository.save(batchEntity);
        paymentRepository.saveAll(paymentEntities);

        // 4. Transactional Outbox Pattern: Save outbox event atomically
        String outboxId = "OUTBOX-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(Map.of(
                    "batchId", batchId,
                    "batchSeq", nextSeq,
                    "merkleRootHex", merkleRootHex,
                    "paymentCount", count,
                    "rail", request.getRail().name()
            ));
        } catch (Exception e) {
            payloadJson = "{\"batchId\":\"" + batchId + "\"}";
        }

        OutboxEventEntity outboxEvent = OutboxEventEntity.builder()
                .outboxId(outboxId)
                .aggregateId(batchId)
                .eventType("BATCH_SIGNED_PQ")
                .payload(payloadJson)
                .status(OutboxStatus.PENDING)
                .createdEpochMs(now)
                .correlationId(correlationId)
                .build();
        outboxEventRepository.save(outboxEvent);

        // 5. Atomic Rail Dispatch Simulation
        MockRailDispatcher.RailDispatchReceipt receipt = mockRailDispatcher.dispatchBatch(batchEntity);
        long dispatchedEpochMs = receipt.dispatchedTimestampEpochMs();

        outboxEvent.setStatus(OutboxStatus.DISPATCHED);
        outboxEvent.setProcessedEpochMs(dispatchedEpochMs);
        outboxEventRepository.save(outboxEvent);

        batchEntity.setStatus(BatchStatus.DISPATCHED);
        batchEntity.setDispatchedEpochMs(dispatchedEpochMs);
        batchRepository.save(batchEntity);

        log.info("[BATCH_SETTLEMENT_COMMITTED] Batch {} containing {} payments signed with ML-DSA-65 and dispatched to {}",
                batchId, count, request.getRail());

        return mapToBatchDetails(batchEntity);
    }

    @Transactional(readOnly = true)
    public BatchDetailsResponse getBatch(String batchId) {
        PaymentBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new BatchNotFoundException("Payment batch not found: " + batchId));
        return mapToBatchDetails(batch);
    }

    @Transactional(readOnly = true)
    public InclusionProofResponse generateInclusionProof(String batchId, String paymentId) {
        PaymentBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new BatchNotFoundException("Payment batch not found: " + batchId));

        List<BatchedPaymentEntity> payments = paymentRepository.findByBatchIdOrderByLeafIndexAsc(batchId);
        if (payments.isEmpty()) {
            throw new IllegalStateException("Batch contains no registered payments: " + batchId);
        }

        BatchedPaymentEntity target = payments.stream()
                .filter(p -> p.getPaymentId().equalsIgnoreCase(paymentId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Payment " + paymentId + " not found in batch " + batchId));

        List<String> leafHashes = payments.stream()
                .map(BatchedPaymentEntity::getLeafHash)
                .toList();

        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leafHashes);
        MerkleInclusionProof proof = merkleTree.generateInclusionProof(
                paymentId,
                target.getLeafIndex(),
                tree.levels(),
                batch.getMerkleRootHex()
        );

        return InclusionProofResponse.builder()
                .paymentId(paymentId)
                .batchId(batchId)
                .leafIndex(target.getLeafIndex())
                .leafHash(target.getLeafHash())
                .debtorAccount(target.getDebtorAccount())
                .creditorAccount(target.getCreditorAccount())
                .amountUsd(target.getAmountUsd())
                .rail(target.getRail())
                .merkleRootHex(batch.getMerkleRootHex())
                .merkleProof(proof)
                .pqSignatureHex(batch.getPqSignatureHex())
                .authorityPublicKeyHex(batch.getAuthorityPublicKeyHex())
                .pqAlgorithm(batch.getPqAlgorithm())
                .build();
    }

    public VerifyPaymentInclusionResponse verifyPaymentInclusion(VerifyPaymentInclusionRequest request) {
        // 1. Recompute leaf hash from plaintext payment fields
        String computedLeafHash = merkleTree.computeLeafHash(
                request.getPaymentId(),
                request.getDebtorAccount(),
                request.getCreditorAccount(),
                request.getAmountUsd(),
                request.getRail().name()
        );

        // 2. Verify Merkle Path up to Root
        boolean validInclusion = merkleTree.verifyInclusionProof(computedLeafHash, request.getMerkleProof());
        if (!validInclusion) {
            log.warn("[MERKLE_PROOF_FAIL] Leaf hash {} does not match audit path to root {}",
                    computedLeafHash, request.getMerkleProof().getMerkleRoot());
        }

        // 3. Verify ML-DSA-65 Signature over Merkle Root
        byte[] merkleRootBytes = Hex.decode(request.getMerkleProof().getMerkleRoot());
        boolean validPqSignature = pqSignerEngine.verifySignature(
                request.getAuthorityPublicKeyHex(),
                merkleRootBytes,
                request.getPqSignatureHex()
        );

        if (!validPqSignature) {
            log.warn("[ML_DSA_65_VERIFY_FAIL] Authority PQ signature rejected for root {}",
                    request.getMerkleProof().getMerkleRoot());
        }

        boolean overallValid = validInclusion && validPqSignature;
        String explanation = overallValid
                ? "Cryptographic verification passed: Payment leaf proven in Merkle root, and Merkle root verified with NIST FIPS 204 ML-DSA-65."
                : (validInclusion ? "Merkle inclusion valid, but Post-Quantum signature is INVALID." : "Merkle inclusion proof INVALID.");

        return VerifyPaymentInclusionResponse.builder()
                .validInclusion(validInclusion)
                .validPqSignature(validPqSignature)
                .overallSettlementValid(overallValid)
                .paymentId(request.getPaymentId())
                .computedLeafHash(computedLeafHash)
                .merkleRootHex(request.getMerkleProof().getMerkleRoot())
                .message(explanation)
                .build();
    }

    @Transactional(readOnly = true)
    public BatchAuditSummaryDto getAuditSummary() {
        long totalBatches = batchRepository.count();
        Long totalPaymentsCount = batchRepository.sumTotalPayments();
        long totalPayments = totalPaymentsCount != null ? totalPaymentsCount : 0L;
        BigDecimal totalVolume = batchRepository.sumTotalVolumeUsd();
        if (totalVolume == null) totalVolume = BigDecimal.ZERO;

        long classicalBytesIfSignedIndividually = totalPayments * ML_DSA_65_SIGNATURE_BYTES;
        long actualPqBytesDispatched = totalBatches * ML_DSA_65_SIGNATURE_BYTES;

        double savingsPercent = 0.0;
        if (classicalBytesIfSignedIndividually > 0) {
            savingsPercent = ((double) (classicalBytesIfSignedIndividually - actualPqBytesDispatched) / classicalBytesIfSignedIndividually) * 100.0;
        }

        List<BatchDetailsResponse> recent = batchRepository.findTop10ByOrderByCreatedEpochMsDesc().stream()
                .map(this::mapToBatchDetails)
                .toList();

        return BatchAuditSummaryDto.builder()
                .totalBatches(totalBatches)
                .totalSettledPayments(totalPayments)
                .totalVolumeSettledUsd(totalVolume)
                .classicalBytesIfSignedIndividually(classicalBytesIfSignedIndividually)
                .actualPqBytesDispatched(actualPqBytesDispatched)
                .overallBandwidthReductionPercentage(savingsPercent)
                .recentBatches(recent)
                .build();
    }

    private BatchDetailsResponse mapToBatchDetails(PaymentBatchEntity b) {
        int count = b.getPaymentCount();
        double amortizedBytes = count > 0 ? (double) ML_DSA_65_SIGNATURE_BYTES / count : ML_DSA_65_SIGNATURE_BYTES;
        double savings = count > 1 ? ((double) (count - 1) / count) * 100.0 : 0.0;

        return BatchDetailsResponse.builder()
                .batchId(b.getBatchId())
                .batchSeq(b.getBatchSeq())
                .paymentCount(b.getPaymentCount())
                .totalVolumeUsd(b.getTotalVolumeUsd())
                .merkleRootHex(b.getMerkleRootHex())
                .pqSignatureHex(b.getPqSignatureHex())
                .authorityPublicKeyHex(b.getAuthorityPublicKeyHex())
                .pqAlgorithm(b.getPqAlgorithm())
                .status(b.getStatus())
                .rail(b.getRail())
                .createdEpochMs(b.getCreatedEpochMs())
                .dispatchedEpochMs(b.getDispatchedEpochMs())
                .correlationId(b.getCorrelationId())
                .rawSignatureBytes(ML_DSA_65_SIGNATURE_BYTES)
                .amortizedBytesPerPayment(amortizedBytes)
                .bandwidthSavingsPercentage(savings)
                .build();
    }
}
