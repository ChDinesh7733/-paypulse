package com.paypulse.payment.clearing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClearingHouseServiceTest {

    private ClearingHouseService clearingHouseService;

    @BeforeEach
    void setUp() {
        clearingHouseService = new ClearingHouseService();
    }

    @Test
    @DisplayName("Clearinghouse proves Zero-Sum Invariant: Sum of all Net Positions must strictly equal 0.00")
    void testZeroSumNettingInvariant() {
        NettingBatchResult result = clearingHouseService.runMultilateralNetting(null);

        assertThat(result).isNotNull();
        assertThat(result.isZeroSumInvariantVerified()).isTrue();
        assertThat(result.getSumOfNetPositions().doubleValue()).isEqualTo(0.0);
        assertThat(result.getMerkleBatchHash()).isNotBlank();
        assertThat(result.getParticipantPositions()).hasSize(6);
    }

    @Test
    @DisplayName("Multilateral Netting achieves > 75% liquidity requirement reduction over RTGS")
    void testLiquidityOptimization() {
        NettingBatchResult result = clearingHouseService.runMultilateralNetting(null);

        assertThat(result.getTotalGrossObligations()).isGreaterThan(result.getTotalNetSettlementRequired());
        assertThat(result.getLiquiditySavingsPercent()).isGreaterThan(75.0);
        assertThat(result.getLiquiditySavingsAmount()).isPositive();
    }

    @Test
    @DisplayName("ISO 20022 pacs.008.001.10 XML generation and schema validation succeeds")
    void testPacs008GenerationAndValidation() {
        Iso20022Message generated = clearingHouseService.generatePacs008(
                "CHASUS33",
                "HBUKGB41",
                new BigDecimal("5000000.00"),
                "USD",
                "SALA"
        );

        assertThat(generated).isNotNull();
        assertThat(generated.getMessageType()).isEqualTo("pacs.008.001.10");
        assertThat(generated.getUetr()).isNotBlank();
        assertThat(generated.getXmlPayload()).contains("FIToFICstmrCdtTrf");
        assertThat(generated.getXmlPayload()).contains("CHASUS33");
        assertThat(generated.getXmlPayload()).contains("HBUKGB41");

        // Validate the generated XML with the validator
        Iso20022Message validated = clearingHouseService.validateIso20022Xml(generated.getXmlPayload());
        assertThat(validated.isValid()).isTrue();
        assertThat(validated.getValidationErrors()).isEmpty();
        assertThat(validated.getUetr()).isEqualTo(generated.getUetr());
        assertThat(validated.getAmount().doubleValue()).isEqualTo(5000000.00);
        assertThat(validated.getCurrency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("ISO 20022 pacs.009.001.10 Financial Institutional transfer generation succeeds")
    void testPacs009Generation() {
        Iso20022Message generated = clearingHouseService.generatePacs009(
                "CITIUS33",
                "BARCGB22",
                new BigDecimal("12500000.00"),
                "USD",
                "NET-BATCH-999"
        );

        assertThat(generated).isNotNull();
        assertThat(generated.getMessageType()).isEqualTo("pacs.009.001.10");
        assertThat(generated.getXmlPayload()).contains("FICdtTrf");
        assertThat(generated.getXmlPayload()).contains("NET-BATCH-999");

        Iso20022Message validated = clearingHouseService.validateIso20022Xml(generated.getXmlPayload());
        assertThat(validated.isValid()).isTrue();
        assertThat(validated.getMessageType()).isEqualTo("pacs.009.001.10");
    }

    @Test
    @DisplayName("Validator rejects malformed XML, illegal BIC codes, and missing tags")
    void testValidationRejectsMalformedXml() {
        // Test malformed XML
        Iso20022Message malformed = clearingHouseService.validateIso20022Xml("<invalid><tag>unclosed");
        assertThat(malformed.isValid()).isFalse();
        assertThat(malformed.getValidationErrors()).isNotEmpty();

        // Test invalid BIC code
        String xmlWithBadBic = """
        <?xml version="1.0" encoding="UTF-8"?>
        <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.10">
          <FIToFICstmrCdtTrf>
            <GrpHdr><MsgId>MSG1</MsgId></GrpHdr>
            <CdtTrfTxInf>
              <PmtId><UETR>c9b1b72b-8a58-4e89-9a29-074411124401</UETR></PmtId>
              <IntrBkSttlmAmt Ccy="USD">100.00</IntrBkSttlmAmt>
              <DbtrAgt><FinInstnId><BICFI>INVALID_BIC_TOO_LONG</BICFI></FinInstnId></DbtrAgt>
              <CdtrAgt><FinInstnId><BICFI>BARCGB22</BICFI></FinInstnId></CdtrAgt>
            </CdtTrfTxInf>
          </FIToFICstmrCdtTrf>
        </Document>
        """;
        Iso20022Message badBicResult = clearingHouseService.validateIso20022Xml(xmlWithBadBic);
        assertThat(badBicResult.isValid()).isFalse();
        assertThat(badBicResult.getValidationErrors().toString()).contains("BICFI invalid format");
    }
}
