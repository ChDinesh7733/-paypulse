package com.paypulse.research.trust.service;

import com.paypulse.research.trust.crypto.CommitmentRangeVerifier;
import com.paypulse.research.trust.exception.InvalidBalanceBandException;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyRequest;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyResponse;
import com.paypulse.research.trust.model.entity.BalanceBandCommitmentEntity;
import com.paypulse.research.trust.repository.BalanceBandCommitmentRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BalanceBandService {

    private static final Logger log = LoggerFactory.getLogger(BalanceBandService.class);
    private final BalanceBandCommitmentRepository commitmentRepository;
    private final CommitmentRangeVerifier rangeVerifier;

    @Transactional
    public BalanceBandVerifyResponse verifyBalanceBand(BalanceBandVerifyRequest request, String correlationId) {
        long now = Instant.now().toEpochMilli();

        // 1. Verify cryptographic commitment and range bounds
        boolean isValid = rangeVerifier.verifyCommitmentAndRange(
                request.getCommitmentHash(),
                request.getBalance(),
                request.getBlindingFactorHex(),
                request.getBandLowerUsd(),
                request.getBandUpperUsd()
        );

        if (!isValid) {
            String reason;
            String computed = rangeVerifier.computeCommitment(request.getBalance(), request.getBlindingFactorHex());
            if (!computed.equalsIgnoreCase(request.getCommitmentHash())) {
                reason = "Cryptographic commitment hash mismatch: committed hash does not match balance and blinding factor.";
            } else {
                reason = String.format("Balance $%s breaches required supervisory band [$%s, $%s].",
                        request.getBalance().toPlainString(),
                        request.getBandLowerUsd().toPlainString(),
                        request.getBandUpperUsd().toPlainString());
            }
            log.warn("[BALANCE_BAND_VERIFICATION_FAILED] Participant: {}, Reason: {}, Corr: {}",
                    request.getParticipantId(), reason, correlationId);
            throw new InvalidBalanceBandException(reason);
        }

        // 2. Persist verified balance band commitment
        String commitmentId = "BAND-CMT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        BalanceBandCommitmentEntity entity = BalanceBandCommitmentEntity.builder()
                .commitmentId(commitmentId)
                .participantId(request.getParticipantId())
                .commitmentHash(request.getCommitmentHash().toLowerCase())
                .bandLowerUsd(request.getBandLowerUsd())
                .bandUpperUsd(request.getBandUpperUsd())
                .isValid(true)
                .verifiedEpochMs(now)
                .build();

        commitmentRepository.save(entity);
        log.info("[BALANCE_BAND_VERIFIED] ID: {}, Participant: {}, Range: [${}, ${}], Corr: {}",
                commitmentId, request.getParticipantId(), request.getBandLowerUsd(), request.getBandUpperUsd(), correlationId);

        return BalanceBandVerifyResponse.builder()
                .commitmentId(commitmentId)
                .participantId(request.getParticipantId())
                .isCommitmentValid(true)
                .isWithinRange(true)
                .bandLowerUsd(request.getBandLowerUsd())
                .bandUpperUsd(request.getBandUpperUsd())
                .proofStatus("SUPERVISOR_SOLVENCY_RANGE_VERIFIED")
                .verifiedEpochMs(now)
                .correlationId(correlationId)
                .realVsSimulatedDisclaimer("REAL: Cryptographic commitment binding and arithmetic range check. SIMULATED: Production would deploy Bulletproofs or Groth16 zk-SNARKs so supervisor never sees the opening balance.")
                .build();
    }
}
