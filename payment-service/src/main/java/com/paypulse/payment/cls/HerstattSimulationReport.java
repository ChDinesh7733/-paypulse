package com.paypulse.payment.cls;

import java.math.BigDecimal;

/**
 * Audit report demonstrating 100% principal protection under Herstatt default failure simulation.
 */
public record HerstattSimulationReport(
        String simulationId,
        String defaultingBank,
        String solventBank,
        String currencyDefaulted,
        BigDecimal defaultAmount,
        String counterpartCurrencyPreserved,
        BigDecimal counterpartAmountPreserved,
        BigDecimal traditionalLossUsd,
        BigDecimal clsProtectedLossUsd,
        String protectionStatus,
        String explanation
) {}
