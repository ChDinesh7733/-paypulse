package com.paypulse.frontier.gate.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskHoldEvaluation {
    private String gtxId;
    private double compositeRiskScore; // 0.00 to 1.00
    private boolean holdInserted;
    private String status;              // "CLEARED" or "HOLD_PENDING_APPROVAL"
    private List<String> triggerReasons;
    private long evaluationTimestamp;
}
