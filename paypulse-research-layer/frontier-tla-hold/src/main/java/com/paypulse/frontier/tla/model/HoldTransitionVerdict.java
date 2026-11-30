package com.paypulse.frontier.tla.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Audit result produced when evaluating a proposed hold state transition.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldTransitionVerdict implements Serializable {

    private String holdId;
    private HoldTransitionAction action;
    private HoldState previousState;
    private HoldState newState;
    private BigDecimal deltaAmount;
    private boolean transitionAllowed;
    private boolean balancePreservationProved;
    private boolean noOverCaptureProved;
    private String rejectionReason;
    private double evaluationLatencyMs;
    private Instant evaluatedAt;
}
