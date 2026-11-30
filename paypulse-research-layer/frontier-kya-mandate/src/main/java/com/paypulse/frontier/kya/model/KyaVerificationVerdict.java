package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Audit verdict produced by the Bank Clearing Gateway after inspecting the KYA delegation chain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaVerificationVerdict implements Serializable {

    private String paymentId;
    private VerificationStatus status;
    private boolean authorizedToExecute;
    private int chainDepthVerified;
    private double verificationLatencyMs;
    private String failureReason;
    private String offendingMandateId;
    private String rootPrincipalId;
    private String leafAgentId;
    private Instant evaluatedAt;
}
