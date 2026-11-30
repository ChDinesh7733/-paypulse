package com.paypulse.payment.clearing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Result of a Multilateral Netting Clearing Cycle.
 */
public class NettingBatchResult {
    private String batchId;
    private Instant cutOffTime;
    private int transactionCount;
    private BigDecimal totalGrossObligations;
    private BigDecimal totalNetSettlementRequired;
    private BigDecimal liquiditySavingsAmount;
    private double liquiditySavingsPercent;
    private boolean zeroSumInvariantVerified;
    private BigDecimal sumOfNetPositions;
    private String merkleBatchHash;
    private List<ClearingMember> participantPositions;

    public NettingBatchResult() {
    }

    public String getBatchId() {
        return batchId;
    }

    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    public Instant getCutOffTime() {
        return cutOffTime;
    }

    public void setCutOffTime(Instant cutOffTime) {
        this.cutOffTime = cutOffTime;
    }

    public int getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(int transactionCount) {
        this.transactionCount = transactionCount;
    }

    public BigDecimal getTotalGrossObligations() {
        return totalGrossObligations;
    }

    public void setTotalGrossObligations(BigDecimal totalGrossObligations) {
        this.totalGrossObligations = totalGrossObligations;
    }

    public BigDecimal getTotalNetSettlementRequired() {
        return totalNetSettlementRequired;
    }

    public void setTotalNetSettlementRequired(BigDecimal totalNetSettlementRequired) {
        this.totalNetSettlementRequired = totalNetSettlementRequired;
    }

    public BigDecimal getLiquiditySavingsAmount() {
        return liquiditySavingsAmount;
    }

    public void setLiquiditySavingsAmount(BigDecimal liquiditySavingsAmount) {
        this.liquiditySavingsAmount = liquiditySavingsAmount;
    }

    public double getLiquiditySavingsPercent() {
        return liquiditySavingsPercent;
    }

    public void setLiquiditySavingsPercent(double liquiditySavingsPercent) {
        this.liquiditySavingsPercent = liquiditySavingsPercent;
    }

    public boolean isZeroSumInvariantVerified() {
        return zeroSumInvariantVerified;
    }

    public void setZeroSumInvariantVerified(boolean zeroSumInvariantVerified) {
        this.zeroSumInvariantVerified = zeroSumInvariantVerified;
    }

    public BigDecimal getSumOfNetPositions() {
        return sumOfNetPositions;
    }

    public void setSumOfNetPositions(BigDecimal sumOfNetPositions) {
        this.sumOfNetPositions = sumOfNetPositions;
    }

    public String getMerkleBatchHash() {
        return merkleBatchHash;
    }

    public void setMerkleBatchHash(String merkleBatchHash) {
        this.merkleBatchHash = merkleBatchHash;
    }

    public List<ClearingMember> getParticipantPositions() {
        return participantPositions;
    }

    public void setParticipantPositions(List<ClearingMember> participantPositions) {
        this.participantPositions = participantPositions;
    }
}
