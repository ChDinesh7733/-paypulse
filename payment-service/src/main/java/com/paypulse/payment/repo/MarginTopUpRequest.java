package com.paypulse.payment.repo;

/**
 * Request payload to pledge additional eligible collateral to cure an active GMRA variation margin call.
 */
public record MarginTopUpRequest(
        String tradeId,
        CollateralItemInput additionalCollateral
) {
}
