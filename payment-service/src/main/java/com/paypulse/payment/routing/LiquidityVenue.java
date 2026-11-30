package com.paypulse.payment.routing;

import java.math.BigDecimal;

/**
 * Liquidity venue for institutional FX and interbank corridor execution.
 */
public class LiquidityVenue {
    private String id;
    private String name;
    private String venueType; // INTERNAL_NOSTRO, INTERBANK_EBS, REUTERS_FXALL, CENTRAL_BANK
    private BigDecimal availableLiquidity;
    private double spreadBps; // Spread in basis points
    private int latencyMs;
    private BigDecimal feeBps;

    public LiquidityVenue() {
    }

    public LiquidityVenue(String id, String name, String venueType, BigDecimal availableLiquidity, double spreadBps, int latencyMs, BigDecimal feeBps) {
        this.id = id;
        this.name = name;
        this.venueType = venueType;
        this.availableLiquidity = availableLiquidity;
        this.spreadBps = spreadBps;
        this.latencyMs = latencyMs;
        this.feeBps = feeBps;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVenueType() {
        return venueType;
    }

    public void setVenueType(String venueType) {
        this.venueType = venueType;
    }

    public BigDecimal getAvailableLiquidity() {
        return availableLiquidity;
    }

    public void setAvailableLiquidity(BigDecimal availableLiquidity) {
        this.availableLiquidity = availableLiquidity;
    }

    public double getSpreadBps() {
        return spreadBps;
    }

    public void setSpreadBps(double spreadBps) {
        this.spreadBps = spreadBps;
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(int latencyMs) {
        this.latencyMs = latencyMs;
    }

    public BigDecimal getFeeBps() {
        return feeBps;
    }

    public void setFeeBps(BigDecimal feeBps) {
        this.feeBps = feeBps;
    }
}
