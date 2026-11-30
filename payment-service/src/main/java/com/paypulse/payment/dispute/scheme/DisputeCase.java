package com.paypulse.payment.dispute.scheme;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Domain model representing an end-to-end Scheme Dispute Case (Visa VROL / Mastercard MasterCom).
 */
public class DisputeCase {
    private final String disputeId;
    private final String chargeId;
    private final SchemeNetwork schemeNetwork;
    private final DisputeReasonCode reasonCode;
    private final BigDecimal disputedAmountUsd;
    private final BigDecimal schemeFeeUsd;
    private final String cardholderPanMasked;
    private final String cardholderName;
    private final String disputeTimestamp;
    private final String deadlineUtc;

    // Disputed Transaction Footprint
    private final String disputedIpAddress;
    private final String disputedDeviceFingerprint;
    private final String disputedShippingAddress;
    private final String disputedCustomerEmail;

    // Compelling Evidence 3.0 Details
    private final List<CompellingEvidenceRecord> historicalEvidence;
    private boolean ce30Eligible;
    private int ce30MatchScore; // 0 to 100%
    private List<String> matchedDataElements;

    // Lifecycle & Settlement
    private DisputeStage currentStage;
    private String ledgerEscrowTransferId;
    private String representmentPacketSummary;
    private String verdict;
    private final List<String> history;

    public DisputeCase(String disputeId, String chargeId, SchemeNetwork schemeNetwork,
                       DisputeReasonCode reasonCode, BigDecimal disputedAmountUsd,
                       BigDecimal schemeFeeUsd, String cardholderPanMasked,
                       String cardholderName, String disputeTimestamp, String deadlineUtc,
                       String disputedIpAddress, String disputedDeviceFingerprint,
                       String disputedShippingAddress, String disputedCustomerEmail,
                       List<CompellingEvidenceRecord> historicalEvidence) {
        this.disputeId = disputeId;
        this.chargeId = chargeId;
        this.schemeNetwork = schemeNetwork;
        this.reasonCode = reasonCode;
        this.disputedAmountUsd = disputedAmountUsd;
        this.schemeFeeUsd = schemeFeeUsd;
        this.cardholderPanMasked = cardholderPanMasked;
        this.cardholderName = cardholderName;
        this.disputeTimestamp = disputeTimestamp;
        this.deadlineUtc = deadlineUtc;
        this.disputedIpAddress = disputedIpAddress;
        this.disputedDeviceFingerprint = disputedDeviceFingerprint;
        this.disputedShippingAddress = disputedShippingAddress;
        this.disputedCustomerEmail = disputedCustomerEmail;
        this.historicalEvidence = historicalEvidence != null ? historicalEvidence : new ArrayList<>();
        this.currentStage = DisputeStage.FIRST_CHARGEBACK;
        this.matchedDataElements = new ArrayList<>();
        this.history = new ArrayList<>();
        this.history.add("[" + disputeTimestamp + "] Chargeback initiated under Reason " + reasonCode.getCode() + " (" + schemeNetwork + ")");
    }

    public String getDisputeId() { return disputeId; }
    public String getChargeId() { return chargeId; }
    public SchemeNetwork getSchemeNetwork() { return schemeNetwork; }
    public DisputeReasonCode getReasonCode() { return reasonCode; }
    public BigDecimal getDisputedAmountUsd() { return disputedAmountUsd; }
    public BigDecimal getSchemeFeeUsd() { return schemeFeeUsd; }
    public String getCardholderPanMasked() { return cardholderPanMasked; }
    public String getCardholderName() { return cardholderName; }
    public String getDisputeTimestamp() { return disputeTimestamp; }
    public String getDeadlineUtc() { return deadlineUtc; }
    public String getDisputedIpAddress() { return disputedIpAddress; }
    public String getDisputedDeviceFingerprint() { return disputedDeviceFingerprint; }
    public String getDisputedShippingAddress() { return disputedShippingAddress; }
    public String getDisputedCustomerEmail() { return disputedCustomerEmail; }
    public List<CompellingEvidenceRecord> getHistoricalEvidence() { return historicalEvidence; }
    public boolean isCe30Eligible() { return ce30Eligible; }
    public void setCe30Eligible(boolean ce30Eligible) { this.ce30Eligible = ce30Eligible; }
    public int getCe30MatchScore() { return ce30MatchScore; }
    public void setCe30MatchScore(int ce30MatchScore) { this.ce30MatchScore = ce30MatchScore; }
    public List<String> getMatchedDataElements() { return matchedDataElements; }
    public void setMatchedDataElements(List<String> matchedDataElements) { this.matchedDataElements = matchedDataElements; }
    public DisputeStage getCurrentStage() { return currentStage; }
    public void setCurrentStage(DisputeStage currentStage) { this.currentStage = currentStage; }
    public String getLedgerEscrowTransferId() { return ledgerEscrowTransferId; }
    public void setLedgerEscrowTransferId(String ledgerEscrowTransferId) { this.ledgerEscrowTransferId = ledgerEscrowTransferId; }
    public String getRepresentmentPacketSummary() { return representmentPacketSummary; }
    public void setRepresentmentPacketSummary(String representmentPacketSummary) { this.representmentPacketSummary = representmentPacketSummary; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
    public List<String> getHistory() { return history; }

    public void addHistoryEvent(String event) {
        this.history.add(event);
    }
}
