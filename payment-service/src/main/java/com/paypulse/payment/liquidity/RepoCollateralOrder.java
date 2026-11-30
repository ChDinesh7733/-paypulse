package com.paypulse.payment.liquidity;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Tri-party Repurchase Agreement (Repo) order executed against central bank collateral.
 */
public class RepoCollateralOrder {
    private String repoId;
    private String collateralType; // US_TREASURIES_10Y, UK_GILTS, GERMAN_BUNDS
    private BigDecimal collateralFaceValue;
    private double haircutPercent; // e.g. 2.0% haircut
    private BigDecimal cashLiquidityReceived;
    private double repoRateBps; // SOFR benchmark e.g. 525 bps (5.25%)
    private int durationHours;
    private Instant pledgedAt;
    private String status; // PLEDGED, MATURED, SETTLED

    public RepoCollateralOrder() {
    }

    public RepoCollateralOrder(String repoId, String collateralType, BigDecimal collateralFaceValue, double haircutPercent,
                               BigDecimal cashLiquidityReceived, double repoRateBps, int durationHours) {
        this.repoId = repoId;
        this.collateralType = collateralType;
        this.collateralFaceValue = collateralFaceValue;
        this.haircutPercent = haircutPercent;
        this.cashLiquidityReceived = cashLiquidityReceived;
        this.repoRateBps = repoRateBps;
        this.durationHours = durationHours;
        this.pledgedAt = Instant.now();
        this.status = "PLEDGED";
    }

    public String getRepoId() { return repoId; }
    public void setRepoId(String repoId) { this.repoId = repoId; }

    public String getCollateralType() { return collateralType; }
    public void setCollateralType(String collateralType) { this.collateralType = collateralType; }

    public BigDecimal getCollateralFaceValue() { return collateralFaceValue; }
    public void setCollateralFaceValue(BigDecimal collateralFaceValue) { this.collateralFaceValue = collateralFaceValue; }

    public double getHaircutPercent() { return haircutPercent; }
    public void setHaircutPercent(double haircutPercent) { this.haircutPercent = haircutPercent; }

    public BigDecimal getCashLiquidityReceived() { return cashLiquidityReceived; }
    public void setCashLiquidityReceived(BigDecimal cashLiquidityReceived) { this.cashLiquidityReceived = cashLiquidityReceived; }

    public double getRepoRateBps() { return repoRateBps; }
    public void setRepoRateBps(double repoRateBps) { this.repoRateBps = repoRateBps; }

    public int getDurationHours() { return durationHours; }
    public void setDurationHours(int durationHours) { this.durationHours = durationHours; }

    public Instant getPledgedAt() { return pledgedAt; }
    public void setPledgedAt(Instant pledgedAt) { this.pledgedAt = pledgedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
