package com.paypulse.research.trust;

import com.paypulse.research.trust.model.dto.TrustAuditReportDto;
import com.paypulse.research.trust.model.dto.TrustPropertyDto;
import com.paypulse.research.trust.model.enums.VerificationType;
import com.paypulse.research.trust.service.TrustRegistryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TrustRegistryControllerTest {

    @Autowired
    private TrustRegistryService registryService;

    @Test
    @DisplayName("Verify honest seed registry contains all 8 required properties and accurate audit calculations")
    @Transactional(readOnly = true)
    public void testTrustRegistryAndAuditReport() {
        // 1. All 8 properties seeded
        List<TrustPropertyDto> all = registryService.getProperties(null, null, null);
        assertEquals(8, all.size(), "Registry must contain 8 seeded properties");

        // 2. Filter by PROVEN
        List<TrustPropertyDto> proven = registryService.getProperties(VerificationType.PROVEN, null, null);
        assertEquals(3, proven.size(), "Must contain 3 PROVEN cryptographic properties");

        // 3. Filter by TRUSTED
        List<TrustPropertyDto> trusted = registryService.getProperties(VerificationType.TRUSTED, null, null);
        assertEquals(5, trusted.size(), "Must contain 5 TRUSTED institutional assumptions");

        // 4. Generate Audit Report
        TrustAuditReportDto report = registryService.generateAuditReport();
        assertNotNull(report);
        assertEquals(8, report.getTotalPropertiesCount());
        assertEquals(3, report.getProvenPropertiesCount());
        assertEquals(5, report.getTrustedPropertiesCount());
        assertEquals(37.5, report.getCryptographicProofCoveragePercent());

        // Total trusted dollar exposure: $25M + $10M + $5M + $50M + $100M = $190,000,000.00
        BigDecimal expectedExposure = new BigDecimal("190000000.00");
        assertEquals(0, expectedExposure.compareTo(report.getTotalTrustedExposureUsd()),
                "Total trusted exposure must exactly equal $190,000,000.00");

        assertTrue(report.getExposureByRiskBearerUsd().containsKey("SETTLEMENT_BANK"));
        assertTrue(report.getExposureByRiskBearerUsd().containsKey("CENTRAL_CLEARINGHOUSE"));
    }
}
