package com.paypulse.payment.swift.gpi;

import java.math.BigDecimal;

public record GpiPaymentInitiationRequest(
    String debtorName,
    String debtorIban,
    String debtorBic,
    String creditorName,
    String creditorIban,
    String creditorBic,
    BigDecimal amount,
    String currency,
    GpiServiceLevel serviceLevel
) {}
