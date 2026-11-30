package com.paypulse.research.rollback.service;

import com.paypulse.research.rollback.crypto.Ed25519AttestationVerifier;
import com.paypulse.research.rollback.engine.PolicyRuleEvaluator;
import com.paypulse.research.rollback.engine.SagaCompensatingExecutionEngine;
import com.paypulse.research.rollback.exception.InvalidAttestationSignatureException;
import com.paypulse.research.rollback.model.dto.RollbackAuditSummaryDto;
import com.paypulse.research.rollback.model.dto.RollbackDecisionResponse;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.entity.RollbackPolicyEntity;
import com.paypulse.research.rollback.model.entity.RollbackRequestEntity;
import com.paypulse.research.rollback.model.enums.OutcomePathway;
import com.paypulse.research.rollback.repository.RollbackPolicyRepository;
import com.paypulse.research.rollback.repository.RollbackRequestRepository;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.util.encoders.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RollbackGovernanceService {

    private static final Logger log = LoggerFactory.getLogger(RollbackGovernanceService.class);

    private final RollbackRequestRepository requestRepository;
    private final RollbackPolicyRepository policyRepository;
    private final PolicyRuleEvaluator policyEvaluator;
    private final Ed25519AttestationVerifier attestationVerifier;
    private final SagaCompensatingExecutionEngine sagaEngine;

    @Transactional
    public RollbackDecisionResponse evaluateAndExecuteRollback(
            RollbackSubmissionRequest request,
            String correlationId
    ) {
        long now = Instant.now().toEpochMilli();

        // 1. Idempotency Check
        Optional<RollbackRequestEntity> existing = requestRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            RollbackRequestEntity prev = existing.get();
            log.info("[IDEMPOTENT_REPLAY] Returning cached decision for key {}, Request: {}, Corr: {}",
                    request.getIdempotencyKey(), prev.getRequestId(), correlationId);
            return toDecisionResponse(prev, true);
        }

        String requestId = "REQ-RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // 2. Cryptographic Attestation Verification (Ed25519)
        byte[] payloadBytes;
        try {
            payloadBytes = Hex.decode(request.getAttestationPayloadHex());
        } catch (Exception e) {
            throw new IllegalArgumentException("attestationPayloadHex is not valid hex: " + e.getMessage());
        }

        boolean isSignatureValid = attestationVerifier.verifySignature(
                request.getAuthorityPublicKeyHex(),
                payloadBytes,
                request.getAttestationSignatureHex()
        );

        if (!isSignatureValid) {
            log.warn("[ATTESTATION_SIGNATURE_TAMPERED] Ed25519 signature invalid for request {}, Corr: {}", requestId, correlationId);
            RollbackRequestEntity deniedEntity = RollbackRequestEntity.builder()
                    .requestId(requestId)
                    .idempotencyKey(request.getIdempotencyKey())
                    .triggerAuthority(request.getTriggerAuthority())
                    .conditionCode(request.getConditionCode())
                    .evidenceType(request.getEvidenceType())
                    .attestationPayloadHex(request.getAttestationPayloadHex())
                    .attestationSignatureHex(request.getAttestationSignatureHex())
                    .authorityPublicKeyHex(request.getAuthorityPublicKeyHex())
                    .amountUsd(request.getAmountUsd())
                    .debtorAccount(request.getDebtorAccount())
                    .creditorAccount(request.getCreditorAccount())
                    .outcomePathway(OutcomePathway.DENY)
                    .rejectionReason("CRYPTOGRAPHIC_ATTESTATION_SIGNATURE_INVALID")
                    .isIdempotentReplayed(false)
                    .createdEpochMs(now)
                    .correlationId(correlationId)
                    .build();
            requestRepository.save(deniedEntity);
            throw new InvalidAttestationSignatureException("Cryptographic Ed25519 signature verification failed over attestation payload");
        }

        // 3. Evaluate Against Versioned Governance Policies (5 Dimensions)
        long elapsedMs = Math.max(0, now - request.getPaymentTimestampEpochMs());
        PolicyRuleEvaluator.EvaluationResult evalResult = policyEvaluator.evaluate(
                request.getTriggerAuthority(),
                request.getConditionCode(),
                request.getEvidenceType(),
                elapsedMs
        );

        String compensationTxId = null;
        String adjudicationCaseId = null;
        String rejectionReason = null;

        if (evalResult.pathway() == OutcomePathway.AUTO_ROLLBACK) {
            // Execute real Saga compensating settlement instruction
            var sagaResult = sagaEngine.executeCompensatingSettlement(
                    requestId,
                    request.getDebtorAccount(),
                    request.getCreditorAccount(),
                    request.getAmountUsd(),
                    correlationId
            );
            compensationTxId = sagaResult.reversalTxId();
        } else if (evalResult.pathway() == OutcomePathway.ADJUDICATION) {
            adjudicationCaseId = "ADJUDICATE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            log.info("[ROUTED_TO_ADJUDICATION] Request {} routed to adjudication tribunal: {}", requestId, adjudicationCaseId);
        } else {
            rejectionReason = evalResult.narrative();
            log.warn("[ROLLBACK_DENIED] Request {} denied: {}", requestId, rejectionReason);
        }

        // 4. Record Audit Entity
        RollbackRequestEntity entity = RollbackRequestEntity.builder()
                .requestId(requestId)
                .idempotencyKey(request.getIdempotencyKey())
                .triggerAuthority(request.getTriggerAuthority())
                .conditionCode(request.getConditionCode())
                .evidenceType(request.getEvidenceType())
                .attestationPayloadHex(request.getAttestationPayloadHex())
                .attestationSignatureHex(request.getAttestationSignatureHex())
                .authorityPublicKeyHex(request.getAuthorityPublicKeyHex())
                .amountUsd(request.getAmountUsd())
                .debtorAccount(request.getDebtorAccount())
                .creditorAccount(request.getCreditorAccount())
                .outcomePathway(evalResult.pathway())
                .compensationTxId(compensationTxId)
                .adjudicationCaseId(adjudicationCaseId)
                .rejectionReason(rejectionReason)
                .isIdempotentReplayed(false)
                .createdEpochMs(now)
                .correlationId(correlationId)
                .build();

        requestRepository.save(entity);

        return RollbackDecisionResponse.builder()
                .requestId(requestId)
                .idempotencyKey(request.getIdempotencyKey())
                .outcomePathway(evalResult.pathway())
                .matchedRuleId(evalResult.matchedRuleId())
                .decisionNarrative(evalResult.narrative())
                .amountUsd(request.getAmountUsd())
                .compensationTxId(compensationTxId)
                .adjudicationCaseId(adjudicationCaseId)
                .rejectionReason(rejectionReason)
                .isIdempotentReplay(false)
                .timestampEpochMs(now)
                .correlationId(correlationId)
                .build();
    }

    @Transactional(readOnly = true)
    public RollbackDecisionResponse getRequestById(String requestId) {
        RollbackRequestEntity entity = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Rollback request not found: " + requestId));
        return toDecisionResponse(entity, false);
    }

    @Transactional(readOnly = true)
    public RollbackAuditSummaryDto getAuditSummary() {
        List<RollbackRequestEntity> all = requestRepository.findAll();
        int total = all.size();
        int autoCount = 0;
        int adjCount = 0;
        int denyCount = 0;
        BigDecimal totalCompensated = BigDecimal.ZERO;
        BigDecimal totalAdjudication = BigDecimal.ZERO;
        Map<String, Integer> byCondition = new HashMap<>();

        for (RollbackRequestEntity r : all) {
            String cond = r.getConditionCode().name();
            byCondition.put(cond, byCondition.getOrDefault(cond, 0) + 1);

            if (r.getOutcomePathway() == OutcomePathway.AUTO_ROLLBACK) {
                autoCount++;
                totalCompensated = totalCompensated.add(r.getAmountUsd());
            } else if (r.getOutcomePathway() == OutcomePathway.ADJUDICATION) {
                adjCount++;
                totalAdjudication = totalAdjudication.add(r.getAmountUsd());
            } else {
                denyCount++;
            }
        }

        var activePolicy = policyEvaluator.getActivePolicy();
        return RollbackAuditSummaryDto.builder()
                .totalRequestsCount(total)
                .autoRollbacksCount(autoCount)
                .adjudicationsCount(adjCount)
                .deniedCount(denyCount)
                .totalAutoCompensatedUsd(totalCompensated)
                .totalAdjudicationPendingUsd(totalAdjudication)
                .requestsByCondition(byCondition)
                .activePolicyId(activePolicy.getPolicyId())
                .activePolicyVersion(activePolicy.getVersion())
                .build();
    }

    @Transactional(readOnly = true)
    public List<RollbackPolicyEntity> listPolicies() {
        return policyRepository.findAll();
    }

    private RollbackDecisionResponse toDecisionResponse(RollbackRequestEntity entity, boolean isReplay) {
        return RollbackDecisionResponse.builder()
                .requestId(entity.getRequestId())
                .idempotencyKey(entity.getIdempotencyKey())
                .outcomePathway(entity.getOutcomePathway())
                .matchedRuleId(entity.getOutcomePathway() == OutcomePathway.AUTO_ROLLBACK ? "RULE-AUTO" : "RULE-ADJUDICATE")
                .decisionNarrative(entity.getOutcomePathway() == OutcomePathway.AUTO_ROLLBACK
                        ? "Compensating Saga settlement instruction executed on double-entry ledger."
                        : (entity.getOutcomePathway() == OutcomePathway.ADJUDICATION
                        ? "Dispute claim routed to adjudication tribunal."
                        : entity.getRejectionReason()))
                .amountUsd(entity.getAmountUsd())
                .compensationTxId(entity.getCompensationTxId())
                .adjudicationCaseId(entity.getAdjudicationCaseId())
                .rejectionReason(entity.getRejectionReason())
                .isIdempotentReplay(isReplay)
                .timestampEpochMs(entity.getCreatedEpochMs())
                .correlationId(entity.getCorrelationId())
                .build();
    }
}
