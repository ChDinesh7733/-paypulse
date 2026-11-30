package com.paypulse.payment.card;

import java.math.BigDecimal;

/**
 * Request payload for card authorization.
 */
public class CardAuthorizationRequest {
    private String token;
    private String rawCardNumber; // If tokenizing on-the-fly
    private String expMonth;
    private String expYear;
    private String cvv;
    private BigDecimal amount;
    private String currency;
    private String merchantId;
    private String terminalId;
    private boolean simulateHighRisk; // Triggers 3DS2 Challenge flow

    public CardAuthorizationRequest() {
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getRawCardNumber() { return rawCardNumber; }
    public void setRawCardNumber(String rawCardNumber) { this.rawCardNumber = rawCardNumber; }

    public String getExpMonth() { return expMonth; }
    public void setExpMonth(String expMonth) { this.expMonth = expMonth; }

    public String getExpYear() { return expYear; }
    public void setExpYear(String expYear) { this.expYear = expYear; }

    public String getCvv() { return cvv; }
    public void setCvv(String cvv) { this.cvv = cvv; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }

    public String getTerminalId() { return terminalId; }
    public void setTerminalId(String terminalId) { this.terminalId = terminalId; }

    public boolean isSimulateHighRisk() { return simulateHighRisk; }
    public void setSimulateHighRisk(boolean simulateHighRisk) { this.simulateHighRisk = simulateHighRisk; }
}
