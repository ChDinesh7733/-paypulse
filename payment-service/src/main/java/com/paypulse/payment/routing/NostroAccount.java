package com.paypulse.payment.routing;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Institutional Nostro account holding foreign currency liquidity at partner central banks.
 */
public class NostroAccount {
    private String accountId;
    private String city;
    private String correspondentBic;
    private String correspondentBankName;
    private String currency;
    private BigDecimal currentBalance;
    private BigDecimal targetBuffer;
    private BigDecimal minimumThreshold;
    private String status; // OPTIMAL, LOW_LIQUIDITY, CRITICAL, REBALANCING
    private Instant lastRebalancedAt;

    public NostroAccount() {
    }

    public NostroAccount(String accountId, String city, String correspondentBic, String correspondentBankName,
                         String currency, BigDecimal currentBalance, BigDecimal targetBuffer, BigDecimal minimumThreshold) {
        this.accountId = accountId;
        this.city = city;
        this.correspondentBic = correspondentBic;
        this.correspondentBankName = correspondentBankName;
        this.currency = currency;
        this.currentBalance = currentBalance;
        this.targetBuffer = targetBuffer;
        this.minimumThreshold = minimumThreshold;
        this.status = updateStatus();
        this.lastRebalancedAt = Instant.now();
    }

    public String updateStatus() {
        if (currentBalance.compareTo(minimumThreshold) < 0) {
            return "CRITICAL";
        } else if (currentBalance.compareTo(targetBuffer.multiply(new BigDecimal("0.75"))) < 0) {
            return "LOW_LIQUIDITY";
        } else {
            return "OPTIMAL";
        }
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCorrespondentBic() {
        return correspondentBic;
    }

    public void setCorrespondentBic(String correspondentBic) {
        this.correspondentBic = correspondentBic;
    }

    public String getCorrespondentBankName() {
        return correspondentBankName;
    }

    public void setCorrespondentBankName(String correspondentBankName) {
        this.correspondentBankName = correspondentBankName;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getCurrentBalance() {
        return currentBalance;
    }

    public void setCurrentBalance(BigDecimal currentBalance) {
        this.currentBalance = currentBalance;
        this.status = updateStatus();
    }

    public BigDecimal getTargetBuffer() {
        return targetBuffer;
    }

    public void setTargetBuffer(BigDecimal targetBuffer) {
        this.targetBuffer = targetBuffer;
    }

    public BigDecimal getMinimumThreshold() {
        return minimumThreshold;
    }

    public void setMinimumThreshold(BigDecimal minimumThreshold) {
        this.minimumThreshold = minimumThreshold;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getLastRebalancedAt() {
        return lastRebalancedAt;
    }

    public void setLastRebalancedAt(Instant lastRebalancedAt) {
        this.lastRebalancedAt = lastRebalancedAt;
    }
}
