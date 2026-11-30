package com.paypulse.payment.swift.gpi;

import java.math.BigDecimal;
import java.time.Instant;

public record GpiCorrespondentHop(
    int hopIndex,
    String senderBic,
    String receiverBic,
    String institutionName,
    String cityCountry,
    GpiPaymentStatus hopStatus,
    long hopLatencyMs,
    BigDecimal deductedFee,
    String currency,
    BigDecimal fxRateApplied,
    Instant timestamp
) {}
