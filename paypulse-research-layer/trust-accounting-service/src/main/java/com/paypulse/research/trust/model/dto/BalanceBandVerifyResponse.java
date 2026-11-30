package com.paypulse.research.trust.model.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceBandVerifyResponse {
    private String commitmentId;
    private String participantId;
    private boolean isCommitmentValid;
    private boolean isWithinRange;
    private BigDecimal bandLowerUsd;
    private BigDecimal bandUpperUsd;
    private String proofStatus; // "SUPERVISOR_SOLVENCY_RANGE_VERIFIED"
    private Long verifiedEpochMs;
    private String correlationId;
    private String realVsSimulatedDisclaimer;
}
