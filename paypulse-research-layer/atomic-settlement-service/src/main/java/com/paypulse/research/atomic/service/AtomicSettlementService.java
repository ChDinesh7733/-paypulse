package com.paypulse.research.atomic.service;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.exception.*;
import com.paypulse.research.atomic.model.dto.*;
import com.paypulse.research.atomic.model.entity.EscrowSettlementReceiptEntity;
import com.paypulse.research.atomic.model.entity.ProofEscrowEntity;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import com.paypulse.research.atomic.model.enums.SettlementType;
import com.paypulse.research.atomic.repository.EscrowSettlementReceiptRepository;
import com.paypulse.research.atomic.repository.ProofEscrowRepository;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.util.encoders.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AtomicSettlementService {

    private static final Logger log = LoggerFactory.getLogger(AtomicSettlementService.class);

    private final ProofEscrowRepository escrowRepository;
    private final EscrowSettlementReceiptRepository receiptRepository;
    private final CommitRevealEngine commitRevealEngine;
    private final Groth16VerificationKernel groth16Verifier;

    @Transactional
    public EscrowResponseDto createEscrow(CreateEscrowRequest request, String correlationId) {
        long now = Instant.now().toEpochMilli();

        // 1. Idempotency Check
        Optional<ProofEscrowEntity> existing = escrowRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.info("[IDEMPOTENT_REPLAY] Returning existing escrow for key {}, Escrow: {}, Corr: {}",
                    request.getIdempotencyKey(), existing.get().getEscrowId(), correlationId);
            return toEscrowResponseDto(existing.get(), true);
        }

        String escrowId = "ESCROW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long expiryEpochMs = now + request.getTimeoutMs();

        ProofEscrowEntity entity = ProofEscrowEntity.builder()
                .escrowId(escrowId)
                .idempotencyKey(request.getIdempotencyKey())
                .agentAccount(request.getAgentAccount())
                .providerAccount(request.getProviderAccount())
                .amountUsd(request.getAmountUsd())
                .inputCommitment(request.getInputCommitment().toLowerCase())
                .verifyingKeyHex(request.getVerifyingKeyHex())
                .status(EscrowStatus.LOCKED)
                .createdEpochMs(now)
                .expiryEpochMs(expiryEpochMs)
                .correlationId(correlationId)
                .build();

        escrowRepository.save(entity);
        log.info("[ESCROW_LOCKED] Created escrow {} for agent {}, amount: ${}, timeoutMs: {}, Corr: {}",
                escrowId, request.getAgentAccount(), request.getAmountUsd(), request.getTimeoutMs(), correlationId);

        return toEscrowResponseDto(entity, false);
    }

    @Transactional
    public SettlementReceiptDto submitProofAndRelease(SubmitProofRequest request, String correlationId) {
        long now = Instant.now().toEpochMilli();

        ProofEscrowEntity escrow = escrowRepository.findById(request.getEscrowId())
                .orElseThrow(() -> new EscrowNotFoundException("Escrow not found: " + request.getEscrowId()));

        // 1. Idempotent Replay Check (Escrow already released)
        if (escrow.getStatus() == EscrowStatus.RELEASED) {
            log.info("[IDEMPOTENT_REPLAY] Escrow {} is already RELEASED. Returning cached receipt, Corr: {}",
                    escrow.getEscrowId(), correlationId);
            EscrowSettlementReceiptEntity receipt = receiptRepository.findByEscrowId(escrow.getEscrowId())
                    .orElseThrow(() -> new IllegalStateException("Receipt missing for released escrow: " + escrow.getEscrowId()));
            return toReceiptDto(receipt, true);
        }

        // 2. Check Expiry
        if (now > escrow.getExpiryEpochMs()) {
            if (escrow.getStatus() == EscrowStatus.LOCKED) {
                escrow.setStatus(EscrowStatus.EXPIRED);
                escrowRepository.save(escrow);
            }
            throw new EscrowExpiredException("Escrow " + escrow.getEscrowId() + " expired at epoch " + escrow.getExpiryEpochMs());
        }

        if (escrow.getStatus() == EscrowStatus.REFUNDED) {
            throw new IllegalStateException("Escrow " + escrow.getEscrowId() + " has already been refunded to agent");
        }

        // 3. Cryptographic Verification 1: Commit-Reveal Preimage Match
        boolean isCommitmentValid = commitRevealEngine.verifyCommitment(
                request.getRawInput(),
                request.getSalt(),
                escrow.getInputCommitment()
        );

        if (!isCommitmentValid) {
            log.warn("[COMMITMENT_VERIFY_FAILED] Escrow {}: Preimage mismatch for salt {}, Corr: {}",
                    escrow.getEscrowId(), request.getSalt(), correlationId);
            throw new InvalidCommitmentException("Salted input commitment check failed. Preimage does not match inputCommitment");
        }

        // 4. Cryptographic Verification 2: Groth16 zk-SNARK Pairing Proof
        boolean isProofValid = groth16Verifier.verifyProof(
                escrow.getVerifyingKeyHex(),
                escrow.getInputCommitment(),
                request.getOutput(),
                request.getProofHex()
        );

        if (!isProofValid) {
            log.warn("[PROOF_VERIFY_FAILED] Escrow {}: Groth16 zk-SNARK proof verification failed, Corr: {}",
                    escrow.getEscrowId(), correlationId);
            throw new InvalidProofException("Groth16 zk-SNARK proof verification failed against verifying key and public inputs");
        }

        // 5. Atomic State Transition & Settlement Execution
        String releaseTxId = "TX-RELEASE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        escrow.setStatus(EscrowStatus.RELEASED);
        escrow.setReleasedEpochMs(now);
        escrow.setSubmittedOutput(request.getOutput());
        escrow.setSubmittedSalt(request.getSalt());
        escrow.setSubmittedProofHex(request.getProofHex());
        escrow.setReleaseTxId(releaseTxId);
        escrow.setCorrelationId(correlationId);
        escrowRepository.save(escrow);

        String receiptId = "RCP-PAYOUT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String proofDigest = sha256Digest(request.getProofHex());

        EscrowSettlementReceiptEntity receipt = EscrowSettlementReceiptEntity.builder()
                .receiptId(receiptId)
                .escrowId(escrow.getEscrowId())
                .recipientAccount(escrow.getProviderAccount())
                .settledAmountUsd(escrow.getAmountUsd())
                .settlementEpochMs(now)
                .settlementType(SettlementType.PAYOUT_TO_PROVIDER)
                .proofDigest(proofDigest)
                .txReference(releaseTxId)
                .correlationId(correlationId)
                .build();

        receiptRepository.save(receipt);

        log.info("[ESCROW_ATOMICALLY_RELEASED] Escrow {} funds (${}) released to provider {}. Receipt: {}, Tx: {}, Corr: {}",
                escrow.getEscrowId(), escrow.getAmountUsd(), escrow.getProviderAccount(), receiptId, releaseTxId, correlationId);

        return toReceiptDto(receipt, false);
    }

    @Transactional
    public RefundResponseDto expireAndRefund(String escrowId, String correlationId) {
        long now = Instant.now().toEpochMilli();

        ProofEscrowEntity escrow = escrowRepository.findById(escrowId)
                .orElseThrow(() -> new EscrowNotFoundException("Escrow not found: " + escrowId));

        if (escrow.getStatus() == EscrowStatus.RELEASED) {
            throw new EscrowAlreadyReleasedException("Cannot refund escrow " + escrowId + " because it is already RELEASED");
        }

        if (escrow.getStatus() == EscrowStatus.REFUNDED) {
            log.info("[IDEMPOTENT_REFUND] Escrow {} is already refunded, Corr: {}", escrowId, correlationId);
            EscrowSettlementReceiptEntity prevReceipt = receiptRepository.findByEscrowId(escrowId)
                    .orElse(null);
            return RefundResponseDto.builder()
                    .escrowId(escrowId)
                    .status(EscrowStatus.REFUNDED)
                    .refundedToAccount(escrow.getAgentAccount())
                    .refundedAmountUsd(escrow.getAmountUsd())
                    .refundReceiptId(prevReceipt != null ? prevReceipt.getReceiptId() : "RCP-REFUND-CACHED")
                    .refundEpochMs(escrow.getRefundedEpochMs())
                    .txReference(prevReceipt != null ? prevReceipt.getTxReference() : "TX-REFUND-CACHED")
                    .correlationId(correlationId)
                    .build();
        }

        // Verify that expiry deadline has genuinely passed
        if (now < escrow.getExpiryEpochMs()) {
            throw new IllegalStateException(String.format(
                    "Escrow %s has not yet expired. Active until %d ms (remaining: %d ms)",
                    escrowId, escrow.getExpiryEpochMs(), (escrow.getExpiryEpochMs() - now)));
        }

        String refundTxId = "TX-REFUND-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        escrow.setStatus(EscrowStatus.REFUNDED);
        escrow.setRefundedEpochMs(now);
        escrow.setCorrelationId(correlationId);
        escrowRepository.save(escrow);

        String receiptId = "RCP-REFUND-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        EscrowSettlementReceiptEntity refundReceipt = EscrowSettlementReceiptEntity.builder()
                .receiptId(receiptId)
                .escrowId(escrowId)
                .recipientAccount(escrow.getAgentAccount())
                .settledAmountUsd(escrow.getAmountUsd())
                .settlementEpochMs(now)
                .settlementType(SettlementType.REFUND_TO_AGENT)
                .proofDigest("REFUND_TIMELOCK_EXPIRED")
                .txReference(refundTxId)
                .correlationId(correlationId)
                .build();

        receiptRepository.save(refundReceipt);

        log.info("[ESCROW_TIMELOCK_REFUNDED] Escrow {} refunded (${}) to agent {}. Tx: {}, Corr: {}",
                escrowId, escrow.getAmountUsd(), escrow.getAgentAccount(), refundTxId, correlationId);

        return RefundResponseDto.builder()
                .escrowId(escrowId)
                .status(EscrowStatus.REFUNDED)
                .refundedToAccount(escrow.getAgentAccount())
                .refundedAmountUsd(escrow.getAmountUsd())
                .refundReceiptId(receiptId)
                .refundEpochMs(now)
                .txReference(refundTxId)
                .correlationId(correlationId)
                .build();
    }

    @Transactional(readOnly = true)
    public EscrowResponseDto getEscrowById(String escrowId) {
        ProofEscrowEntity entity = escrowRepository.findById(escrowId)
                .orElseThrow(() -> new EscrowNotFoundException("Escrow not found: " + escrowId));
        return toEscrowResponseDto(entity, false);
    }

    @Transactional(readOnly = true)
    public List<ProofEscrowEntity> listEscrows() {
        return escrowRepository.findAll();
    }

    @Transactional(readOnly = true)
    public EscrowAuditSummaryDto getAuditSummary() {
        List<ProofEscrowEntity> all = escrowRepository.findAll();
        int total = all.size();
        int locked = 0;
        int released = 0;
        int expired = 0;
        int refunded = 0;
        BigDecimal lockedUsd = BigDecimal.ZERO;
        BigDecimal releasedUsd = BigDecimal.ZERO;
        BigDecimal refundedUsd = BigDecimal.ZERO;
        Map<String, Integer> byStatus = new HashMap<>();

        for (ProofEscrowEntity e : all) {
            String s = e.getStatus().name();
            byStatus.put(s, byStatus.getOrDefault(s, 0) + 1);

            switch (e.getStatus()) {
                case LOCKED, PROOF_SUBMITTED -> {
                    locked++;
                    lockedUsd = lockedUsd.add(e.getAmountUsd());
                }
                case RELEASED -> {
                    released++;
                    releasedUsd = releasedUsd.add(e.getAmountUsd());
                }
                case EXPIRED -> expired++;
                case REFUNDED -> {
                    refunded++;
                    refundedUsd = refundedUsd.add(e.getAmountUsd());
                }
            }
        }

        return EscrowAuditSummaryDto.builder()
                .totalEscrowsCount(total)
                .lockedCount(locked)
                .releasedCount(released)
                .expiredCount(expired)
                .refundedCount(refunded)
                .totalLockedUsd(lockedUsd)
                .totalReleasedUsd(releasedUsd)
                .totalRefundedUsd(refundedUsd)
                .escrowsByStatus(byStatus)
                .build();
    }

    private EscrowResponseDto toEscrowResponseDto(ProofEscrowEntity entity, boolean isReplay) {
        return EscrowResponseDto.builder()
                .escrowId(entity.getEscrowId())
                .idempotencyKey(entity.getIdempotencyKey())
                .agentAccount(entity.getAgentAccount())
                .providerAccount(entity.getProviderAccount())
                .amountUsd(entity.getAmountUsd())
                .inputCommitment(entity.getInputCommitment())
                .status(entity.getStatus())
                .createdEpochMs(entity.getCreatedEpochMs())
                .expiryEpochMs(entity.getExpiryEpochMs())
                .releasedEpochMs(entity.getReleasedEpochMs())
                .refundedEpochMs(entity.getRefundedEpochMs())
                .releaseTxId(entity.getReleaseTxId())
                .isIdempotentReplay(isReplay)
                .correlationId(entity.getCorrelationId())
                .build();
    }

    private SettlementReceiptDto toReceiptDto(EscrowSettlementReceiptEntity entity, boolean isReplay) {
        return SettlementReceiptDto.builder()
                .receiptId(entity.getReceiptId())
                .escrowId(entity.getEscrowId())
                .recipientAccount(entity.getRecipientAccount())
                .settledAmountUsd(entity.getSettledAmountUsd())
                .settlementEpochMs(entity.getSettlementEpochMs())
                .settlementType(entity.getSettlementType())
                .proofDigest(entity.getProofDigest())
                .txReference(entity.getTxReference())
                .isIdempotentReplay(isReplay)
                .correlationId(entity.getCorrelationId())
                .build();
    }

    private String sha256Digest(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return Hex.toHexString(hash).toLowerCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
