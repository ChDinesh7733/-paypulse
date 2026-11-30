package com.paypulse.payment.sovereign;

/**
 * Audit report comparing unhedged interbank contagion vs. Autonomous AI LOLR intervention.
 */
public record ContagionSimulationReport(
        String simulationId,
        String initialShockBankId,
        double initialDepositRunPercent,
        SystemicContagionRiskLevel contagionRiskLevel,
        int dominoDefaultCountWithoutAi,
        int dominoDefaultCountWithAi,
        double systemicLossWithoutInterventionUsd,
        double systemicLossWithAiInterventionUsd,
        double liquidityInjectedByLolrUsd,
        boolean cascadeAverted,
        long executionTimeMs,
        String interventionNarrative
) {}
