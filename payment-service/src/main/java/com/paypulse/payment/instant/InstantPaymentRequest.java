package com.paypulse.payment.instant;

import java.math.BigDecimal;

public record InstantPaymentRequest(
    InstantRailType railType,
    String payerVpa,
    String payeeVpa,
    BigDecimal amountUsd,
    String remittanceInfo,
    int simulatedBankLatencyMs
) {
    public InstantPaymentRequest {
        if (amountUsd == null || amountUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be strictly positive");
        }
        if (payerVpa == null || payerVpa.isBlank()) {
            throw new IllegalArgumentException("Payer address/VPA is required");
        }
        if (payeeVpa == null || payeeVpa.isBlank()) {
            throw new IllegalArgumentException("Payee address/VPA is required");
        }
    }
}
