package com.paypulse.payment.issuing.b2b;

import java.math.BigDecimal;

public record B2bAuthorizationRequest(
    String cardToken,
    BigDecimal amount,
    String currency,
    String mcc,
    String merchantName,
    String merchantId,
    String terminalId
) {}
