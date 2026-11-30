package com.paypulse.payment.compliance.bsa;

import java.math.BigDecimal;
import java.util.List;

/**
 * Model representing an institutional FinCEN BSA filing document (SAR/CTR).
 */
public class BsaReport {
    private final String reportId;
    private final BsaReportType reportType;
    private final BsaSubject subject;
    private final List<BsaTransaction> transactions;
    private final BigDecimal aggregatedAmountUsd;
    private final String detectionReason;
    private String aiNarrative;
    private String xmlPayload;
    private String sha256DigitalSignature;
    private String trackingId;
    private BsaFilingStatus filingStatus;
    private final String detectionTimestamp;
    private String acceptanceTimestamp;
    private String transmissionLatencyMs;

    public BsaReport(String reportId, BsaReportType reportType, BsaSubject subject,
                     List<BsaTransaction> transactions, BigDecimal aggregatedAmountUsd,
                     String detectionReason, String detectionTimestamp) {
        this.reportId = reportId;
        this.reportType = reportType;
        this.subject = subject;
        this.transactions = transactions;
        this.aggregatedAmountUsd = aggregatedAmountUsd;
        this.detectionReason = detectionReason;
        this.detectionTimestamp = detectionTimestamp;
        this.filingStatus = BsaFilingStatus.DETECTED;
    }

    public String getReportId() { return reportId; }
    public BsaReportType getReportType() { return reportType; }
    public BsaSubject getSubject() { return subject; }
    public List<BsaTransaction> getTransactions() { return transactions; }
    public BigDecimal getAggregatedAmountUsd() { return aggregatedAmountUsd; }
    public String getDetectionReason() { return detectionReason; }
    public String getAiNarrative() { return aiNarrative; }
    public void setAiNarrative(String aiNarrative) { this.aiNarrative = aiNarrative; }
    public String getXmlPayload() { return xmlPayload; }
    public void setXmlPayload(String xmlPayload) { this.xmlPayload = xmlPayload; }
    public String getSha256DigitalSignature() { return sha256DigitalSignature; }
    public void setSha256DigitalSignature(String sha256DigitalSignature) { this.sha256DigitalSignature = sha256DigitalSignature; }
    public String getTrackingId() { return trackingId; }
    public void setTrackingId(String trackingId) { this.trackingId = trackingId; }
    public BsaFilingStatus getFilingStatus() { return filingStatus; }
    public void setFilingStatus(BsaFilingStatus filingStatus) { this.filingStatus = filingStatus; }
    public String getDetectionTimestamp() { return detectionTimestamp; }
    public String getAcceptanceTimestamp() { return acceptanceTimestamp; }
    public void setAcceptanceTimestamp(String acceptanceTimestamp) { this.acceptanceTimestamp = acceptanceTimestamp; }
    public String getTransmissionLatencyMs() { return transmissionLatencyMs; }
    public void setTransmissionLatencyMs(String transmissionLatencyMs) { this.transmissionLatencyMs = transmissionLatencyMs; }
}
