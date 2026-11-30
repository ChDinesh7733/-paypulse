package com.paypulse.research.trust.model.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpendingAuthorityVerifyResponse {
    private String authorityId;
    private String algorithm; // "ED25519"
    private boolean isSignatureValid;
    private boolean isAuthorizedWithinLimit;
    private BigDecimal amountUsd;
    private BigDecimal maxSingleTxLimitUsd;
    private String verificationStatus; // "AUTHORIZATION_PROVEN_CRYPTOGRAPHICALLY"
    private String correlationId;
    private Long verifiedEpochMs;
}
