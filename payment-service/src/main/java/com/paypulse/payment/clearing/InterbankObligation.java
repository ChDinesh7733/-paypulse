package com.paypulse.payment.clearing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * An individual gross interbank obligation pending clearing.
 */
public class InterbankObligation {
    private String id;
    private String debtorBic;
    private String creditorBic;
    private BigDecimal amount;
    private String currency;
    private String uetr;
    private String purposeCode;
    private Instant timestamp;

    public InterbankObligation() {
        this.id = UUID.randomUUID().toString();
        this.uetr = UUID.randomUUID().toString();
        this.timestamp = Instant.now();
    }

    public InterbankObligation(String debtorBic, String creditorBic, BigDecimal amount, String currency, String purposeCode) {
        this.id = UUID.randomUUID().toString();
        this.debtorBic = debtorBic;
        this.creditorBic = creditorBic;
        this.amount = amount;
        this.currency = currency;
        this.purposeCode = purposeCode;
        this.uetr = UUID.randomUUID().toString();
        this.timestamp = Instant.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDebtorBic() {
        return debtorBic;
    }

    public void setDebtorBic(String debtorBic) {
        this.debtorBic = debtorBic;
    }

    public String getCreditorBic() {
        return creditorBic;
    }

    public void setCreditorBic(String creditorBic) {
        this.creditorBic = creditorBic;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getUetr() {
        return uetr;
    }

    public void setUetr(String uetr) {
        this.uetr = uetr;
    }

    public String getPurposeCode() {
        return purposeCode;
    }

    public void setPurposeCode(String purposeCode) {
        this.purposeCode = purposeCode;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
