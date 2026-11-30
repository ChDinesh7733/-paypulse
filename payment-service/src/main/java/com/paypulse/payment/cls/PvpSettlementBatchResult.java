package com.paypulse.payment.cls;

import java.math.BigDecimal;
import java.util.List;

/**
 * Result of an atomic Payment-versus-Payment (PVP) settlement execution batch.
 */
public record PvpSettlementBatchResult(
        String batchId,
        int settledTradesCount,
        int currenciesSettled,
        BigDecimal herstattRiskEliminatedUsd,
        BigDecimal totalVolumeUsd,
        List<String> settledInstructionIds,
        long settledAtEpochMs,
        String status
) {}
