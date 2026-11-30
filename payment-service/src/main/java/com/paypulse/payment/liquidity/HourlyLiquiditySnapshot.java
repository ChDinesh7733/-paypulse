package com.paypulse.payment.liquidity;

import java.math.BigDecimal;

/**
 * Hourly intraday liquidity projection snapshot compliant with BCBS 248 metrics.
 */
public class HourlyLiquiditySnapshot {
    private String hourLabel; // e.g. "09:00", "10:00", ..., "18:00"
    private BigDecimal expectedInflows;
    private BigDecimal expectedOutflows;
    private BigDecimal netHourlyChange;
    private BigDecimal projectedBalance;
    private BigDecimal confidenceLowerP10;
    private BigDecimal confidenceUpperP90;
    private String marketEvent; // e.g. "Tokyo Settlement", "London Batch Cutoff", "Fedwire Opening"
    private String riskStatus; // OPTIMAL, BUFFER_WARNING, DEFICIT_BREACH

    public HourlyLiquiditySnapshot() {
    }

    public HourlyLiquiditySnapshot(String hourLabel, BigDecimal expectedInflows, BigDecimal expectedOutflows,
                                   BigDecimal projectedBalance, BigDecimal confidenceLowerP10, BigDecimal confidenceUpperP90,
                                   String marketEvent, String riskStatus) {
        this.hourLabel = hourLabel;
        this.expectedInflows = expectedInflows;
        this.expectedOutflows = expectedOutflows;
        this.netHourlyChange = expectedInflows.subtract(expectedOutflows);
        this.projectedBalance = projectedBalance;
        this.confidenceLowerP10 = confidenceLowerP10;
        this.confidenceUpperP90 = confidenceUpperP90;
        this.marketEvent = marketEvent;
        this.riskStatus = riskStatus;
    }

    public String getHourLabel() { return hourLabel; }
    public void setHourLabel(String hourLabel) { this.hourLabel = hourLabel; }

    public BigDecimal getExpectedInflows() { return expectedInflows; }
    public void setExpectedInflows(BigDecimal expectedInflows) { this.expectedInflows = expectedInflows; }

    public BigDecimal getExpectedOutflows() { return expectedOutflows; }
    public void setExpectedOutflows(BigDecimal expectedOutflows) { this.expectedOutflows = expectedOutflows; }

    public BigDecimal getNetHourlyChange() { return netHourlyChange; }
    public void setNetHourlyChange(BigDecimal netHourlyChange) { this.netHourlyChange = netHourlyChange; }

    public BigDecimal getProjectedBalance() { return projectedBalance; }
    public void setProjectedBalance(BigDecimal projectedBalance) { this.projectedBalance = projectedBalance; }

    public BigDecimal getConfidenceLowerP10() { return confidenceLowerP10; }
    public void setConfidenceLowerP10(BigDecimal confidenceLowerP10) { this.confidenceLowerP10 = confidenceLowerP10; }

    public BigDecimal getConfidenceUpperP90() { return confidenceUpperP90; }
    public void setConfidenceUpperP90(BigDecimal confidenceUpperP90) { this.confidenceUpperP90 = confidenceUpperP90; }

    public String getMarketEvent() { return marketEvent; }
    public void setMarketEvent(String marketEvent) { this.marketEvent = marketEvent; }

    public String getRiskStatus() { return riskStatus; }
    public void setRiskStatus(String riskStatus) { this.riskStatus = riskStatus; }
}
