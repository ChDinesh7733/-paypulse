package com.paypulse.payment.repo;

/**
 * Lifecycle states of an institutional SIFMA / ICMA Global Master Repurchase Agreement (GMRA) trade.
 */
public enum RepoTradeStatus {
    /** Trade is active and collateral coverage exceeds required haircut thresholds */
    ACTIVE,

    /** Mark-to-market collateral valuation breach; GMRA variation margin call issued */
    MARGIN_CALL,

    /** Cash principal + ACT/360 interest repaid; collateral title returned via atomic DvP */
    MATURED_SETTLED,

    /** Failure to cure margin call or default on repurchase price; collateral liquidated */
    DEFAULTED
}
