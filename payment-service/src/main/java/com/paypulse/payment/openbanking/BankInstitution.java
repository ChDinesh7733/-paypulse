package com.paypulse.payment.openbanking;

import java.util.List;

/**
 * Global banking institution participating in the Open Banking FDX network.
 */
public record BankInstitution(
    String institutionId,
    String name,
    String country,
    String bic,
    List<String> supportedRails,
    String apiStatus
) {}
