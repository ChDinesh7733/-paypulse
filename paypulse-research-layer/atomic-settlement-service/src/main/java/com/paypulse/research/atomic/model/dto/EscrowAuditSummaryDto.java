package com.paypulse.research.atomic.model.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscrowAuditSummaryDto {
    private int totalEscrowsCount;
    private int lockedCount;
    private int releasedCount;
    private int expiredCount;
    private int refundedCount;
    private BigDecimal totalLockedUsd;
    private BigDecimal totalReleasedUsd;
    private BigDecimal totalRefundedUsd;
    private Map<String, Integer> escrowsByStatus;
}
