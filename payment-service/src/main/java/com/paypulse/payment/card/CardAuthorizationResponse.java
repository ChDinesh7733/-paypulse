package com.paypulse.payment.card;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Result of card scheme authorization and 3DS2 flow.
 */
public class CardAuthorizationResponse {
    private String authorizationId;
    private String stan; // Field 11: System Trace Audit Number
    private String authCode; // Field 38: Approval code e.g. AUTH92
    private String responseCode; // Field 39: "00" Approved, "51" Insufficient Funds
    private String status; // APPROVED, DECLINED, 3DS_CHALLENGE_REQUIRED
    private String cardBrand;
    private String maskedPan;
    private BigDecimal amount;
    private String currency;
    private String threeDsFlow; // FRICTIONLESS or CHALLENGE_STEP_UP
    private String eci; // Electronic Commerce Indicator: "05" Fully Authenticated, "06" Merchant Attempt
    private String cavv; // Cardholder Authentication Verification Value (Cryptogram)
    private String rawIso8583Request;
    private String rawIso8583Response;
    private String bitmapHex;
    private Instant authorizedAt;

    public CardAuthorizationResponse() {
    }

    public String getAuthorizationId() { return authorizationId; }
    public void setAuthorizationId(String authorizationId) { this.authorizationId = authorizationId; }

    public String getStan() { return stan; }
    public void setStan(String stan) { this.stan = stan; }

    public String getAuthCode() { return authCode; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }

    public String getResponseCode() { return responseCode; }
    public void setResponseCode(String responseCode) { this.responseCode = responseCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCardBrand() { return cardBrand; }
    public void setCardBrand(String cardBrand) { this.cardBrand = cardBrand; }

    public String getMaskedPan() { return maskedPan; }
    public void setMaskedPan(String maskedPan) { this.maskedPan = maskedPan; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getThreeDsFlow() { return threeDsFlow; }
    public void setThreeDsFlow(String threeDsFlow) { this.threeDsFlow = threeDsFlow; }

    public String getEci() { return eci; }
    public void setEci(String eci) { this.eci = eci; }

    public String getCavv() { return cavv; }
    public void setCavv(String cavv) { this.cavv = cavv; }

    public String getRawIso8583Request() { return rawIso8583Request; }
    public void setRawIso8583Request(String rawIso8583Request) { this.rawIso8583Request = rawIso8583Request; }

    public String getRawIso8583Response() { return rawIso8583Response; }
    public void setRawIso8583Response(String rawIso8583Response) { this.rawIso8583Response = rawIso8583Response; }

    public String getBitmapHex() { return bitmapHex; }
    public void setBitmapHex(String bitmapHex) { this.bitmapHex = bitmapHex; }

    public Instant getAuthorizedAt() { return authorizedAt; }
    public void setAuthorizedAt(Instant authorizedAt) { this.authorizedAt = authorizedAt; }
}
