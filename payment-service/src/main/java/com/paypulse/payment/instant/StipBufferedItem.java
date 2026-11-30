package com.paypulse.payment.instant;

import java.math.BigDecimal;
import java.time.Instant;

public record StipBufferedItem(
    String stipItemId,
    String e2eId,
    InstantRailType railType,
    BigDecimal amountUsd,
    String payerVpa,
    String payeeVpa,
    Instant queuedTimestamp,
    String status,
    String reconciliationProofHash
) {}
