package com.paypulse.payment.cbdc;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Institutional Proof-of-Solvency Attestation Document with Merkle Root and Solvency Ratio.
 */
public record SolvencyAttestation(
    String attestationId,
    String rootHash,
    BigDecimal totalLiabilitiesUsd,
    BigDecimal totalReserveAssetsUsd,
    BigDecimal solvencyRatioPercent,
    boolean isSolvent,
    int leafCount,
    Instant timestamp,
    String digitalSignature
) {}
