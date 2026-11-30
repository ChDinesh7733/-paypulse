package com.paypulse.research.trust.model.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NullifierSpendResponse {
    private String nullifierHash;
    private String status; // "NULLIFIER_ACCEPTED_AND_SPENT"
    private BigDecimal amountUsd;
    private String spentByAccount;
    private String txReference;
    private Long spentEpochMs;
    private String correlationId;
    private String proofStatus; // "CRYPTOGRAPHICALLY_VERIFIED_DOUBLE_SPEND_PREVENTED"
}
