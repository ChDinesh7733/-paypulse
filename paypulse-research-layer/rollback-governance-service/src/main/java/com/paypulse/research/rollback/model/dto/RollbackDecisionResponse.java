package com.paypulse.research.rollback.model.dto;

import com.paypulse.research.rollback.model.enums.OutcomePathway;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RollbackDecisionResponse {
    private String requestId;
    private String idempotencyKey;
    private OutcomePathway outcomePathway;
    private String matchedRuleId;
    private String decisionNarrative;
    private BigDecimal amountUsd;
    private String compensationTxId;
    private String adjudicationCaseId;
    private String rejectionReason;
    private boolean isIdempotentReplay;
    private Long timestampEpochMs;
    private String correlationId;
}
