package com.paypulse.payment.ach;

import java.math.BigDecimal;

public record AchDirectDebitRequest(
    String individualName,
    String routingNumber,
    String accountNumber,
    BigDecimal amount,
    AchTransactionCode transactionCode,
    AchSecCode secCode,
    String paymentDescription
) {}
