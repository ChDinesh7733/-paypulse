package com.paypulse.payment.dispute.scheme;

import java.math.BigDecimal;

/**
 * Historical qualifying transaction record evaluated under Visa Compelling Evidence 3.0 (CE 3.0).
 */
public record CompellingEvidenceRecord(
        String txId,
        String timestampIso,
        int daysPrior,
        String ipAddress,
        String deviceFingerprint,
        String shippingAddress,
        String customerEmail,
        BigDecimal amountUsd,
        boolean undisputed
) {}
