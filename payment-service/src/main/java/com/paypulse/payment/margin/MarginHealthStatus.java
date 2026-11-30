package com.paypulse.payment.margin;

/**
 * Institutional SPAN-grade margin health status.
 */
public enum MarginHealthStatus {
    /** Margin Health > 150%: Normal operations, new orders allowed */
    HEALTHY,
    
    /** 100% < Margin Health <= 150%: High margin utilization warning */
    WARNING,
    
    /** 80% < Margin Health <= 100%: Soft breach, margin call issued with cure grace window */
    MARGIN_CALL,
    
    /** Margin Health <= 80%: Hard breach, immediate sub-10ms auto-liquidation bot triggered */
    HARD_LIQUIDATION
}
