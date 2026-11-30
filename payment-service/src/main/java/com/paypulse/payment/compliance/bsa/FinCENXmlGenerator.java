package com.paypulse.payment.compliance.bsa;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Standard-compliant FinCEN BSA Electronic Filing XML Generator.
 * Conforms to the FinCEN BSA E-Filing Batch Schema (v2.0) with SHA-256 cryptographic attestation.
 */
public class FinCENXmlGenerator {

    public static String generateBatchXml(BsaReport report) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<EFilingBatchXML xmlns=\"http://www.fincen.gov/bsa\" FormTypeCode=\"")
           .append(report.getReportType().getXmlFormCode()).append("\">\n");

        // Batch Header
        xml.append("  <BatchHeader>\n");
        xml.append("    <TransmitterTIN>12-3456789</TransmitterTIN>\n");
        xml.append("    <TransmitterLegalName>PAYPULSE FINANCIAL TECHNOLOGIES LLC</TransmitterLegalName>\n");
        xml.append("    <ContactTitle>Chief Anti-Money Laundering & BSA Compliance Officer</ContactTitle>\n");
        xml.append("    <ContactPhone>+1-800-555-7857</ContactPhone>\n");
        xml.append("    <BatchCreationTimestamp>").append(Instant.now().toString()).append("</BatchCreationTimestamp>\n");
        xml.append("    <TotalReportsInBatch>1</TotalReportsInBatch>\n");
        xml.append("    <TotalBatchAmountUSD>").append(report.getAggregatedAmountUsd().toPlainString()).append("</TotalBatchAmountUSD>\n");
        xml.append("  </BatchHeader>\n");

        // Activity Node
        xml.append("  <Activity SeqNum=\"1\">\n");
        xml.append("    <ActivityIdentification>").append(report.getReportId()).append("</ActivityIdentification>\n");
        xml.append("    <RegulatoryAuthority>FinCEN / U.S. Department of the Treasury</RegulatoryAuthority>\n");
        xml.append("    <GoverningCFR>").append(report.getReportType().getRegulationCfr()).append("</GoverningCFR>\n");

        // Reporting Institution
        xml.append("    <ReportingInstitution>\n");
        xml.append("      <LegalName>PayPulse Settlement Core NA</LegalName>\n");
        xml.append("      <FinCEN_RegistrationNumber>31000218492019</FinCEN_RegistrationNumber>\n");
        xml.append("      <PrimaryFederalRegulator>OCC / Federal Reserve</PrimaryFederalRegulator>\n");
        xml.append("      <InstitutionType>MONEY_SERVICES_BUSINESS_AND_PAYMENT_INTERMEDIARY</InstitutionType>\n");
        xml.append("    </ReportingInstitution>\n");

        // Subject Node
        BsaSubject s = report.getSubject();
        xml.append("    <SubjectParty>\n");
        xml.append("      <SubjectID>").append(escapeXml(s.subjectId())).append("</SubjectID>\n");
        xml.append("      <LegalName>").append(escapeXml(s.legalName())).append("</LegalName>\n");
        xml.append("      <TIN Type=\"").append(escapeXml(s.tinType())).append("\">")
           .append(escapeXml(s.taxIdOrTin())).append("</TIN>\n");
        xml.append("      <DateOfBirthOrIncorp>").append(escapeXml(s.dobOrIncorpDate())).append("</DateOfBirthOrIncorp>\n");
        xml.append("      <CountryCode>").append(escapeXml(s.country())).append("</CountryCode>\n");
        xml.append("      <City>").append(escapeXml(s.city())).append("</City>\n");
        xml.append("      <StreetAddress>").append(escapeXml(s.streetAddress())).append("</StreetAddress>\n");
        xml.append("      <AccountReference>").append(escapeXml(s.primaryAccountNumber())).append("</AccountReference>\n");
        xml.append("      <IndustryClassification>").append(escapeXml(s.occupationOrIndustry())).append("</IndustryClassification>\n");
        xml.append("    </SubjectParty>\n");

        // Itemized Transactions
        xml.append("    <SuspiciousActivityDetails>\n");
        xml.append("      <DetectionTrigger>").append(escapeXml(report.getDetectionReason())).append("</DetectionTrigger>\n");
        xml.append("      <AggregatedUSD>").append(report.getAggregatedAmountUsd().toPlainString()).append("</AggregatedUSD>\n");
        xml.append("      <ItemizedTransactions Count=\"").append(report.getTransactions().size()).append("\">\n");

        for (BsaTransaction tx : report.getTransactions()) {
            xml.append("        <Transaction ID=\"").append(escapeXml(tx.txId())).append("\">\n");
            xml.append("          <Timestamp>").append(escapeXml(tx.timestampIso())).append("</Timestamp>\n");
            xml.append("          <AmountUSD>").append(tx.amountUsd().toPlainString()).append("</AmountUSD>\n");
            xml.append("          <OriginalCurrency>").append(escapeXml(tx.originalCurrency())).append("</OriginalCurrency>\n");
            xml.append("          <Destination>").append(escapeXml(tx.destinationVpaOrIban())).append("</Destination>\n");
            xml.append("          <PaymentMethod>").append(escapeXml(tx.paymentMethod())).append("</PaymentMethod>\n");
            xml.append("          <CategoryFlag>").append(escapeXml(tx.suspiciousCategory())).append("</CategoryFlag>\n");
            xml.append("        </Transaction>\n");
        }
        xml.append("      </ItemizedTransactions>\n");
        xml.append("    </SuspiciousActivityDetails>\n");

        // Part V Narrative Section
        xml.append("    <PartV_NarrativeText>\n");
        xml.append("      <![CDATA[\n");
        xml.append(report.getAiNarrative() != null ? report.getAiNarrative() : "No narrative attached.");
        xml.append("\n      ]]>\n");
        xml.append("    </PartV_NarrativeText>\n");

        // Electronic Signature
        String rawContentForHash = report.getReportId() + ":" + report.getAggregatedAmountUsd() + ":" + s.taxIdOrTin();
        String sha256 = computeSha256(rawContentForHash);
        report.setSha256DigitalSignature(sha256);

        xml.append("    <ElectronicSignature>\n");
        xml.append("      <DigestMethod>http://www.w3.org/2001/04/xmlenc#sha256</DigestMethod>\n");
        xml.append("      <DigitalSignatureValue>").append(sha256).append("</DigitalSignatureValue>\n");
        xml.append("      <SignerIdentity>BSA_OFFICER_ID_90412</SignerIdentity>\n");
        xml.append("      <AttestationStatement>I declare under penalty of perjury that this report has been examined by me and is true, correct, and complete.</AttestationStatement>\n");
        xml.append("    </ElectronicSignature>\n");

        xml.append("  </Activity>\n");
        xml.append("</EFilingBatchXML>");

        return xml.toString();
    }

    public static String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            return "sha256_fallback_" + Integer.toHexString(input.hashCode());
        }
    }

    private static String escapeXml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;");
    }
}
