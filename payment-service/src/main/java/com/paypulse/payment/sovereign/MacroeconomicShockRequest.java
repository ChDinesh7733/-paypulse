package com.paypulse.payment.sovereign;

/**
 * Request payload to simulate macroeconomic shocks (stagflation, output gap shocks, credit cycle shifts).
 */
public record MacroeconomicShockRequest(
        double inflationShockPercent,
        double outputGapPercent,
        double creditGdpGapPercent
) {}
