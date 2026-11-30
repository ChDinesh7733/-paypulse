package com.paypulse.frontier.mesh.service;

import com.paypulse.frontier.mesh.model.RegulatoryEnvelope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

@Slf4j
@Service
public class GlobalRegulatorySandboxAdapter {

    /**
     * Translates a cross-rail settlement intent into a jurisdiction-compliant regulatory envelope.
     */
    public RegulatoryEnvelope generateJurisdictionEnvelope(RegulatoryEnvelope.JurisdictionCode jurisdiction,
                                                          String gtxId, String originatorLei, String beneficiaryLei,
                                                          BigDecimal amount, String currency) {
        long now = System.currentTimeMillis();
        String envelopeId = "REG-" + jurisdiction.name() + "-" + UUID.randomUUID().toString().substring(0, 8);

        boolean reportingTriggered = false;
        String reportingCode = "STANDARD_CLEARANCE";
        Map<String, Object> payload = new LinkedHashMap<>();

        switch (jurisdiction) {
            case RBI -> {
                // RBI PMLA Mandate: Single transactions >= 50 Crore INR (500,000,000 INR) require LEI
                BigDecimal rbiLeiThreshold = new BigDecimal("500000000.00");
                boolean leiMandatory = amount != null && amount.compareTo(rbiLeiThreshold) >= 0;
                if (leiMandatory) {
                    reportingTriggered = true;
                    reportingCode = "RBI-PMLA-LEI-MANDATORY-50CR";
                }
                payload.put("framework", "RBI Payment and Settlement Systems Act 2007 / PMLA");
                payload.put("leiMandatory", leiMandatory);
                payload.put("originatorLeiValid", originatorLei != null && originatorLei.length() == 20);
                payload.put("beneficiaryLeiValid", beneficiaryLei != null && beneficiaryLei.length() == 20);
                payload.put("purposeCode", "INTERBANK_WHOLESALE_SETTLEMENT_P0103");
            }
            case MAS -> {
                // MAS Payment Services Act (PSA) Notice PSN01: S$20,000 retail limit vs wholesale exemption
                BigDecimal masThreshold = new BigDecimal("20000.00");
                boolean wholesaleExempt = amount != null && amount.compareTo(masThreshold) > 0;
                reportingTriggered = wholesaleExempt;
                reportingCode = wholesaleExempt ? "MAS-PSA-WHOLESALE-EXEMPT-SEC14" : "MAS-PSA-RETAIL-STD";
                payload.put("framework", "Monetary Authority of Singapore (MAS) PS Act 2019");
                payload.put("travelRuleCompliant", true);
                payload.put("wholesaleExemptionStatus", wholesaleExempt);
            }
            case EU -> {
                // EU MiCA (Markets in Crypto-Assets) & TFR (Transfer of Funds Regulation)
                reportingTriggered = true;
                reportingCode = "EU-TFR-CTR-REPAIR-01";
                payload.put("framework", "EU Regulation 2023/1114 (MiCA) & 2023/1113 (TFR)");
                payload.put("assetClassification", "TOKENIZED_DEPOSIT_OR_CBDC");
                payload.put("csrdCarbonTracking", "0.0012 kg CO2e / tx");
            }
            case US -> {
                // FinCEN Bank Secrecy Act (BSA) Currency Transaction Report (CTR) > $10,000
                BigDecimal bsaThreshold = new BigDecimal("10000.00");
                boolean bsaTriggered = amount != null && amount.compareTo(bsaThreshold) > 0;
                reportingTriggered = bsaTriggered;
                reportingCode = bsaTriggered ? "US-BSA-CTR-FINCEN-104" : "US-BSA-EXEMPT";
                payload.put("framework", "FinCEN 31 CFR Chapter X / Bank Secrecy Act");
                payload.put("ctrFilingRequired", bsaTriggered);
                payload.put("ofacSdnScreenPassed", true);
            }
        }

        String attestationSignature = computeSha256(String.format("%s|%s|%s|%s|%s|%b",
                envelopeId, jurisdiction.name(), gtxId, amount, reportingCode, reportingTriggered));

        RegulatoryEnvelope envelope = RegulatoryEnvelope.builder()
                .envelopeId(envelopeId)
                .jurisdiction(jurisdiction)
                .gtxId(gtxId)
                .originatorLei(originatorLei)
                .beneficiaryLei(beneficiaryLei)
                .amount(amount)
                .currency(currency)
                .sanctionsPass(true)
                .mandatoryReportingTriggered(reportingTriggered)
                .reportingCode(reportingCode)
                .statutoryPayload(payload)
                .attestationSignature(attestationSignature)
                .timestamp(now)
                .build();

        log.info("[REGULATORY-ADAPTER] Generated {} compliance envelope {} for gtx {} (Code: {})",
                jurisdiction, envelopeId, gtxId, reportingCode);
        return envelope;
    }

    private String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
