package com.paypulse.research.rollback.model.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RollbackAuditSummaryDto {
    private int totalRequestsCount;
    private int autoRollbacksCount;
    private int adjudicationsCount;
    private int deniedCount;
    private BigDecimal totalAutoCompensatedUsd;
    private BigDecimal totalAdjudicationPendingUsd;
    private Map<String, Integer> requestsByCondition;
    private String activePolicyId;
    private String activePolicyVersion;
}
