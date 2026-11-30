package com.paypulse.frontier.mesh;

import com.paypulse.frontier.mesh.model.RegulatoryEnvelope;
import com.paypulse.frontier.mesh.service.GlobalRegulatorySandboxAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Global Regulatory Sandbox Adapters (RBI, MAS, EU, US) Tests")
class GlobalRegulatoryAdapterTest {

    private final GlobalRegulatorySandboxAdapter adapter = new GlobalRegulatorySandboxAdapter();

    @Test
    @DisplayName("RBI Adapter: Transactions >= 50 Crore INR must trigger mandatory LEI reporting")
    void shouldTriggerRbiLeiFor50Crore() {
        BigDecimal fiftyCrore = new BigDecimal("500000000.00");
        RegulatoryEnvelope env = adapter.generateJurisdictionEnvelope(
                RegulatoryEnvelope.JurisdictionCode.RBI, "GTX-RBI-01",
                "335800QG1J47W87Y0978", "549300DC667D33967814", fiftyCrore, "INR");

        assertNotNull(env);
        assertTrue(env.isMandatoryReportingTriggered());
        assertEquals("RBI-PMLA-LEI-MANDATORY-50CR", env.getReportingCode());
        assertTrue((Boolean) env.getStatutoryPayload().get("leiMandatory"));
    }

    @Test
    @DisplayName("MAS Adapter: Wholesale transactions (> S$20,000) must trigger wholesale exemption reporting")
    void shouldHandleMasWholesaleExemption() {
        BigDecimal wholesaleAmount = new BigDecimal("100000.00");
        RegulatoryEnvelope env = adapter.generateJurisdictionEnvelope(
                RegulatoryEnvelope.JurisdictionCode.MAS, "GTX-MAS-01",
                null, null, wholesaleAmount, "SGD");

        assertNotNull(env);
        assertTrue(env.isMandatoryReportingTriggered());
        assertEquals("MAS-PSA-WHOLESALE-EXEMPT-SEC14", env.getReportingCode());
    }

    @Test
    @DisplayName("EU Adapter: Must attach MiCA tokenized asset classification and TFR compliance")
    void shouldAttachEuMicaAndTfr() {
        RegulatoryEnvelope env = adapter.generateJurisdictionEnvelope(
                RegulatoryEnvelope.JurisdictionCode.EU, "GTX-EU-01",
                "7H6GLXDRUGQFU57RNE97", "784F5XWPLTWKTBV3E584", new BigDecimal("50000.00"), "EUR");

        assertNotNull(env);
        assertEquals("EU-TFR-CTR-REPAIR-01", env.getReportingCode());
        assertEquals("TOKENIZED_DEPOSIT_OR_CBDC", env.getStatutoryPayload().get("assetClassification"));
    }

    @Test
    @DisplayName("US Adapter: Transactions > $10,000 must trigger FinCEN BSA CTR reporting")
    void shouldTriggerUsFinCenCtr() {
        RegulatoryEnvelope env = adapter.generateJurisdictionEnvelope(
                RegulatoryEnvelope.JurisdictionCode.US, "GTX-US-01",
                null, null, new BigDecimal("15000.00"), "USD");

        assertNotNull(env);
        assertTrue(env.isMandatoryReportingTriggered());
        assertEquals("US-BSA-CTR-FINCEN-104", env.getReportingCode());
        assertTrue((Boolean) env.getStatutoryPayload().get("ctrFilingRequired"));
    }
}
