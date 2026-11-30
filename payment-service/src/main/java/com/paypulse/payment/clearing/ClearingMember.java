package com.paypulse.payment.clearing;

import java.math.BigDecimal;

/**
 * Model representing a Financial Institution participating in the
 * Multilateral Netting Clearinghouse.
 */
public class ClearingMember {
    private String bic;
    private String institutionName;
    private String country;
    private String centralBankId;
    private BigDecimal initialReserve;
    private BigDecimal grossInflow;
    private BigDecimal grossOutflow;
    private BigDecimal netSettlementPosition;

    public ClearingMember() {
    }

    public ClearingMember(String bic, String institutionName, String country, String centralBankId, BigDecimal initialReserve) {
        this.bic = bic;
        this.institutionName = institutionName;
        this.country = country;
        this.centralBankId = centralBankId;
        this.initialReserve = initialReserve;
        this.grossInflow = BigDecimal.ZERO;
        this.grossOutflow = BigDecimal.ZERO;
        this.netSettlementPosition = BigDecimal.ZERO;
    }

    public String getBic() {
        return bic;
    }

    public void setBic(String bic) {
        this.bic = bic;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public void setInstitutionName(String institutionName) {
        this.institutionName = institutionName;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getCentralBankId() {
        return centralBankId;
    }

    public void setCentralBankId(String centralBankId) {
        this.centralBankId = centralBankId;
    }

    public BigDecimal getInitialReserve() {
        return initialReserve;
    }

    public void setInitialReserve(BigDecimal initialReserve) {
        this.initialReserve = initialReserve;
    }

    public BigDecimal getGrossInflow() {
        return grossInflow;
    }

    public void setGrossInflow(BigDecimal grossInflow) {
        this.grossInflow = grossInflow;
    }

    public BigDecimal getGrossOutflow() {
        return grossOutflow;
    }

    public void setGrossOutflow(BigDecimal grossOutflow) {
        this.grossOutflow = grossOutflow;
    }

    public BigDecimal getNetSettlementPosition() {
        return netSettlementPosition;
    }

    public void setNetSettlementPosition(BigDecimal netSettlementPosition) {
        this.netSettlementPosition = netSettlementPosition;
    }
}
