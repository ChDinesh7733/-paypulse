package com.paypulse.frontier.mesh.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegulatoryEnvelope {

    public enum JurisdictionCode {
        RBI, // Reserve Bank of India
        MAS, // Monetary Authority of Singapore
        EU,  // European Union (MiCA / TFR)
        US   // United States (FinCEN / BSA)
    }

    private String envelopeId;
    private JurisdictionCode jurisdiction;
    private String gtxId;
    private String originatorLei;
    private String beneficiaryLei;
    private BigDecimal amount;
    private String currency;
    private boolean sanctionsPass;
    private boolean mandatoryReportingTriggered;
    private String reportingCode;                // e.g. "RBI-PMLA-LEI", "MAS-PSA-SEC14", "EU-TFR-CTR", "US-BSA-CTR"
    private Map<String, Object> statutoryPayload; // Jurisdiction-specific compliance disclosures
    private String attestationSignature;
    private long timestamp;
}
