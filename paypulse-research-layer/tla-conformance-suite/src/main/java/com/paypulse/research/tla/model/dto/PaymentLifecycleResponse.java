package com.paypulse.research.tla.model.dto;

import com.paypulse.research.tla.model.enums.PaymentState;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentLifecycleResponse {
    private String paymentId;
    private String idempotencyKey;
    private String debtorAccount;
    private String creditorAccount;
    private BigDecimal amountUsd;
    private PaymentState state;
    private boolean authExpired;
    private int captureCount;
    private Long authExpiryEpochMs;
    private Long createdEpochMs;
    private Long updatedEpochMs;
    private Long settledEpochMs;
    private boolean isIdempotentReplay;
    private String correlationId;
}
