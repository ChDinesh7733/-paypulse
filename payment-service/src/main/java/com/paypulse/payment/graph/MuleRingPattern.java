package com.paypulse.payment.graph;

/**
 * Typology classifications for money mule rings and multi-hop smurfing attacks.
 */
public enum MuleRingPattern {
    FAN_OUT_SMURFING(
        "Fan-Out Smurfing Dispersal",
        "A single source rapidly disperses high-value illicit funds across multiple intermediary mule accounts."
    ),
    FAN_IN_AGGREGATION(
        "Fan-In Mule Aggregation Hub",
        "Multiple mule accounts rapidly consolidate split transfers into a single cashout conduit or OTC exchange."
    ),
    CIRCULAR_WASH_ROUNDTRIP(
        "Circular Wash Trading / Round-Tripping",
        "Multi-hop closed loop transfer path (A -> B -> C -> A) designed to fabricate transactional volume or obscure fund origins."
    ),
    DEVICE_FINGERPRINT_CLUSTERING(
        "Synthetic Identity Device Collision",
        "Multiple distinct account personas operating concurrently from identical hardware canvas/device fingerprints."
    );

    private final String title;
    private final String description;

    MuleRingPattern(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
}
