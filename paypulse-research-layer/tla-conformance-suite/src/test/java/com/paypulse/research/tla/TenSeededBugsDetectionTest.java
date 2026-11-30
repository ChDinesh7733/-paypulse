package com.paypulse.research.tla;

import com.paypulse.research.tla.conformance.SeededBugType;
import com.paypulse.research.tla.conformance.TlaConformanceHarness;
import com.paypulse.research.tla.model.dto.TlaVerificationReportDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TenSeededBugsDetectionTest {

    @Autowired
    private TlaConformanceHarness conformanceHarness;

    @Test
    @DisplayName("Verify TLA+ Conformance Harness catches 10/10 Seeded Bugs through mathematical invariant violations")
    public void testAllTenSeededBugsDetected() {
        TlaVerificationReportDto report = conformanceHarness.runFullConformanceVerification();

        assertNotNull(report);
        assertEquals(10, report.getSeededBugsTotal(), "Must test all 10 seeded bugs");
        assertEquals(10, report.getSeededBugsCaught(), "All 10 seeded bugs must be intercepted by TLA+ invariants");
        assertTrue(report.isAllBugsDetected(), "allBugsDetected flag must be true");
        assertEquals(8, report.getTotalSafetyInvariantsChecked());
        assertEquals(3, report.getTotalLivenessPropertiesSpecified());

        // Verify that every single bug is individually verified as caught
        for (TlaVerificationReportDto.BugDetectionResult result : report.getBugResults()) {
            assertTrue(result.isCaught(), "Seeded bug [" + result.getBugName() + "] was not caught by conformance harness!");
            assertNotNull(result.getDetectionMessage());
            assertTrue(result.getDetectionMessage().startsWith("SUCCESS:"),
                    "Detection message must confirm interception: " + result.getDetectionMessage());
        }

        // Verify all 8 safety invariants are active
        assertEquals(8, report.getSafetyInvariantsStatus().size());
        report.getSafetyInvariantsStatus().values().forEach(status -> assertTrue(status));
    }

    @Test
    @DisplayName("Verify individual Double-Capture Race bug is caught by InvNoDoubleCapture")
    public void testDoubleCaptureRaceSpecificallyCaught() {
        var result = conformanceHarness.testSingleBug(SeededBugType.DOUBLE_CAPTURE_RACE);
        assertTrue(result.isCaught());
        assertEquals("InvNoDoubleCapture", result.getExpectedInvariantViolated());
        assertTrue(result.getDetectionMessage().contains("InvNoDoubleCapture"));
    }

    @Test
    @DisplayName("Verify Balance Inflation (money printing) is caught by InvBalanceConservation")
    public void testBalanceInflationSpecificallyCaught() {
        var result = conformanceHarness.testSingleBug(SeededBugType.BALANCE_INFLATION);
        assertTrue(result.isCaught());
        assertEquals("InvBalanceConservation", result.getExpectedInvariantViolated());
        assertTrue(result.getDetectionMessage().contains("InvBalanceConservation"));
    }
}
