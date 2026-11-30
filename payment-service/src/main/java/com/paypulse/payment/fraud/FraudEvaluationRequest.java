package com.paypulse.payment.fraud;

import java.math.BigDecimal;
import java.util.UUID;

public record FraudEvaluationRequest(
        UUID sourceWalletId,
        UUID targetWalletId,
        BigDecimal amount,
        Integer simulatedHour,
        Integer simulatedTxCount
) {}
