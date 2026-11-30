package com.paypulse.payment.microstructure;

/**
 * Types of predatory algorithmic and high-frequency trading behaviors detected by the Sniffer.
 */
public enum PredatoryHftPatternType {
    QUOTE_STUFFING(
            "Quote Stuffing Congestion",
            "Flooding matching engine with >500 msgs/sec with >98% cancel rate to induce microsecond latency advantage"
    ),
    SPOOFING_LAYERING(
            "Spoofing & Non-Bona Fide Layering",
            "Posting large non-bona fide depth orders to manipulate mid-price, executing opposite side, then cancelling"
    ),
    MOMENTUM_IGNITION(
            "Momentum Ignition Sweep",
            "Aggressive multi-tier sweep designed to trigger resting stop-loss cascades and artificial price runs"
    ),
    LATENCY_ARBITRAGE_SNIPE(
            "Cross-Venue Latency Arbitrage",
            "Exploiting microsecond feed propagation delays across fragmented dark pools and central limit order books"
    );

    private final String displayName;
    private final String description;

    PredatoryHftPatternType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
