package com.paypulse.payment.liquidity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Complete intraday forecast evaluation result under BCBS 248.
 */
public class LiquidityForecastResult {
    private String forecastId;
    private Instant calculatedAt;
    private BigDecimal startingReserveBalance;
    private BigDecimal peakProjectedBalance;
    private BigDecimal troughProjectedBalance;
    private BigDecimal minimumRegulatoryBuffer;
    private double liquidityCoverageRatioPercent;
    private boolean deficitRiskDetected;
    private String projectedDeficitHour;
    private BigDecimal projectedDeficitAmount;
    private List<HourlyLiquiditySnapshot> hourlySnapshots;
    private List<RepoCollateralOrder> activeRepoOrders;

    public LiquidityForecastResult() {
    }

    public String getForecastId() { return forecastId; }
    public void setForecastId(String forecastId) { this.forecastId = forecastId; }

    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }

    public BigDecimal getStartingReserveBalance() { return startingReserveBalance; }
    public void setStartingReserveBalance(BigDecimal startingReserveBalance) { this.startingReserveBalance = startingReserveBalance; }

    public BigDecimal getPeakProjectedBalance() { return peakProjectedBalance; }
    public void setPeakProjectedBalance(BigDecimal peakProjectedBalance) { this.peakProjectedBalance = peakProjectedBalance; }

    public BigDecimal getTroughProjectedBalance() { return troughProjectedBalance; }
    public void setTroughProjectedBalance(BigDecimal troughProjectedBalance) { this.troughProjectedBalance = troughProjectedBalance; }

    public BigDecimal getMinimumRegulatoryBuffer() { return minimumRegulatoryBuffer; }
    public void setMinimumRegulatoryBuffer(BigDecimal minimumRegulatoryBuffer) { this.minimumRegulatoryBuffer = minimumRegulatoryBuffer; }

    public double getLiquidityCoverageRatioPercent() { return liquidityCoverageRatioPercent; }
    public void setLiquidityCoverageRatioPercent(double liquidityCoverageRatioPercent) { this.liquidityCoverageRatioPercent = liquidityCoverageRatioPercent; }

    public boolean isDeficitRiskDetected() { return deficitRiskDetected; }
    public void setDeficitRiskDetected(boolean deficitRiskDetected) { this.deficitRiskDetected = deficitRiskDetected; }

    public String getProjectedDeficitHour() { return projectedDeficitHour; }
    public void setProjectedDeficitHour(String projectedDeficitHour) { this.projectedDeficitHour = projectedDeficitHour; }

    public BigDecimal getProjectedDeficitAmount() { return projectedDeficitAmount; }
    public void setProjectedDeficitAmount(BigDecimal projectedDeficitAmount) { this.projectedDeficitAmount = projectedDeficitAmount; }

    public List<HourlyLiquiditySnapshot> getHourlySnapshots() { return hourlySnapshots; }
    public void setHourlySnapshots(List<HourlyLiquiditySnapshot> hourlySnapshots) { this.hourlySnapshots = hourlySnapshots; }

    public List<RepoCollateralOrder> getActiveRepoOrders() { return activeRepoOrders; }
    public void setActiveRepoOrders(List<RepoCollateralOrder> activeRepoOrders) { this.activeRepoOrders = activeRepoOrders; }
}
