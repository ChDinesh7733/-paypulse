package com.paypulse.research.atomic.model.dto;

import com.paypulse.research.atomic.model.enums.EscrowStatus;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscrowResponseDto {
    private String escrowId;
    private String idempotencyKey;
    private String agentAccount;
    private String providerAccount;
    private BigDecimal amountUsd;
    private String inputCommitment;
    private EscrowStatus status;
    private Long createdEpochMs;
    private Long expiryEpochMs;
    private Long releasedEpochMs;
    private Long refundedEpochMs;
    private String releaseTxId;
    private boolean isIdempotentReplay;
    private String correlationId;
}
