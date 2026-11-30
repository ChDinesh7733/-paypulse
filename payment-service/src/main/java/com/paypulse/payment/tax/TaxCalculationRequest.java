package com.paypulse.payment.tax;

import java.math.BigDecimal;

public record TaxCalculationRequest(
    String merchantId,
    BigDecimal grossAmount,
    String currency,
    BigDecimal platformFee
) {}
