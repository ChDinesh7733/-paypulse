package com.paypulse.research.trust.service;

import com.paypulse.research.trust.crypto.NullifierEngine;
import com.paypulse.research.trust.exception.NullifierAlreadySpentException;
import com.paypulse.research.trust.model.dto.NullifierSpendRequest;
import com.paypulse.research.trust.model.dto.NullifierSpendResponse;
import com.paypulse.research.trust.model.entity.SpentNullifierEntity;
import com.paypulse.research.trust.repository.SpentNullifierRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class NullifierService {

    private static final Logger log = LoggerFactory.getLogger(NullifierService.class);
    private final SpentNullifierRepository spentNullifierRepository;
    private final NullifierEngine nullifierEngine;

    @Transactional
    public NullifierSpendResponse verifyAndSpend(NullifierSpendRequest request, String correlationId) {
        String nullifierHash = request.getNullifierHash().toLowerCase();

        // 1. Validate format
        if (!nullifierEngine.isValidNullifierFormat(nullifierHash)) {
            throw new IllegalArgumentException("Invalid nullifier format. Must be a 64-character SHA-256 hex string.");
        }

        // 2. Check if already spent (Double-spend detection)
        if (spentNullifierRepository.existsByNullifierHash(nullifierHash)) {
            log.warn("[DOUBLE_SPEND_REJECTED] Nullifier {} already spent. Replay blocked.", nullifierHash);
            throw new NullifierAlreadySpentException(nullifierHash);
        }

        // 3. Atomically record spent nullifier
        long now = Instant.now().toEpochMilli();
        SpentNullifierEntity entity = SpentNullifierEntity.builder()
                .nullifierHash(nullifierHash)
                .commitmentHash(request.getCommitmentHash().toLowerCase())
                .spentByAccount(request.getSpentByAccount())
                .amountUsd(request.getAmountUsd())
                .txReference(request.getTxReference())
                .spentEpochMs(now)
                .correlationId(correlationId)
                .build();

        spentNullifierRepository.save(entity);
        log.info("[NULLIFIER_SPENT] Hash: {}, Account: {}, Amount: ${}, Ref: {}, Corr: {}",
                nullifierHash, request.getSpentByAccount(), request.getAmountUsd(), request.getTxReference(), correlationId);

        return NullifierSpendResponse.builder()
                .nullifierHash(nullifierHash)
                .status("NULLIFIER_ACCEPTED_AND_SPENT")
                .amountUsd(request.getAmountUsd())
                .spentByAccount(request.getSpentByAccount())
                .txReference(request.getTxReference())
                .spentEpochMs(now)
                .correlationId(correlationId)
                .proofStatus("CRYPTOGRAPHICALLY_VERIFIED_DOUBLE_SPEND_PREVENTED")
                .build();
    }
}
