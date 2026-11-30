package com.paypulse.research.trust.exception;

import java.math.BigDecimal;

public class SpendingLimitExceededException extends RuntimeException {
    public SpendingLimitExceededException(BigDecimal amount, BigDecimal limit) {
        super(String.format("Spending amount $%s exceeds authority maximum single transaction limit $%s",
                amount.toPlainString(), limit.toPlainString()));
    }
}
