package com.paypulse.research.trust.service;

import com.paypulse.research.trust.crypto.Ed25519AuthorityVerifier;
import com.paypulse.research.trust.exception.InvalidSpendingAuthorityException;
import com.paypulse.research.trust.exception.SpendingLimitExceededException;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyRequest;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyResponse;
import com.paypulse.research.trust.model.entity.SpendingAuthorityKeyEntity;
import com.paypulse.research.trust.repository.SpendingAuthorityKeyRepository;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.util.encoders.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class SpendingAuthorityService {

    private static final Logger log = LoggerFactory.getLogger(SpendingAuthorityService.class);
    private final SpendingAuthorityKeyRepository keyRepository;
    private final Ed25519AuthorityVerifier ed25519Verifier;

    @Transactional(readOnly = true)
    public SpendingAuthorityVerifyResponse verifyAuthoritySignature(
            SpendingAuthorityVerifyRequest request,
            String correlationId
    ) {
        long now = Instant.now().toEpochMilli();

        // 1. Fetch registered spending authority key
        SpendingAuthorityKeyEntity keyEntity = keyRepository.findByAuthorityIdAndIsRevokedFalse(request.getAuthorityId())
                .orElseThrow(() -> new InvalidSpendingAuthorityException(
                        "Spending authority key not found or has been revoked: " + request.getAuthorityId()));

        // 2. Check key expiration
        if (keyEntity.getValidUntilEpochMs() != null && keyEntity.getValidUntilEpochMs() < now) {
            log.warn("[SPENDING_KEY_EXPIRED] Key {} expired at {}", keyEntity.getAuthorityId(), keyEntity.getValidUntilEpochMs());
            throw new InvalidSpendingAuthorityException("Spending authority key has expired: " + request.getAuthorityId());
        }

        // 3. Enforce maximum single transaction spending limit
        if (request.getAmountUsd().compareTo(keyEntity.getMaxSingleTxLimitUsd()) > 0) {
            log.warn("[SPENDING_LIMIT_BREACH] Requested ${} exceeds limit ${} on key {}",
                    request.getAmountUsd(), keyEntity.getMaxSingleTxLimitUsd(), keyEntity.getAuthorityId());
            throw new SpendingLimitExceededException(request.getAmountUsd(), keyEntity.getMaxSingleTxLimitUsd());
        }

        // 4. Verify Ed25519 digital signature cryptographically
        byte[] payloadBytes;
        try {
            payloadBytes = Hex.decode(request.getPayloadBytesHex());
        } catch (Exception e) {
            throw new IllegalArgumentException("payloadBytesHex is not valid hex: " + e.getMessage());
        }

        boolean isValid = ed25519Verifier.verifySignature(
                keyEntity.getPublicKeyHex(),
                payloadBytes,
                request.getSignatureHex()
        );

        if (!isValid) {
            log.warn("[INVALID_ED25519_SIGNATURE] Authority: {}, Corr: {}", request.getAuthorityId(), correlationId);
            throw new InvalidSpendingAuthorityException("Cryptographic Ed25519 signature verification failed for authority: "
                    + request.getAuthorityId());
        }

        log.info("[SPENDING_AUTH_VERIFIED] Authority: {}, Amount: ${}, Corr: {}",
                keyEntity.getAuthorityId(), request.getAmountUsd(), correlationId);

        return SpendingAuthorityVerifyResponse.builder()
                .authorityId(keyEntity.getAuthorityId())
                .algorithm(keyEntity.getAlgorithm())
                .isSignatureValid(true)
                .isAuthorizedWithinLimit(true)
                .amountUsd(request.getAmountUsd())
                .maxSingleTxLimitUsd(keyEntity.getMaxSingleTxLimitUsd())
                .verificationStatus("AUTHORIZATION_PROVEN_CRYPTOGRAPHICALLY")
                .correlationId(correlationId)
                .verifiedEpochMs(now)
                .build();
    }
}
