package com.paypulse.payment.liquidity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class LiquidityForecastingServiceTest {

    private LiquidityForecastingService service;

    @BeforeEach
    void setUp() {
        service = new LiquidityForecastingService();
    }

    @Test
    @DisplayName("Baseline forecast computes 10-hour intraday curve compliant with BCBS 248 metrics")
    void testBaselineForecastIsOptimal() {
        LiquidityForecastResult result = service.generateForecast(null);

        assertThat(result).isNotNull();
        assertThat(result.getHourlySnapshots()).hasSize(10);
        assertThat(result.getPeakProjectedBalance()).isGreaterThan(result.getTroughProjectedBalance());
        assertThat(result.getLiquidityCoverageRatioPercent()).isGreaterThan(100.0);
        assertThat(result.isDeficitRiskDetected()).isFalse();
    }

    @Test
    @DisplayName("Injected stress surge at 14:30 Fedwire opening triggers deficit detection")
    void testStressEventTriggersDeficitRisk() {
        // Inject $28M unexpected outflow surge at 14:30
        LiquidityForecastResult stressed = service.generateForecast(new BigDecimal("28000000.00"));

        assertThat(stressed.isDeficitRiskDetected()).isTrue();
        assertThat(stressed.getProjectedDeficitHour()).isEqualTo("14:30");
        assertThat(stressed.getProjectedDeficitAmount()).isPositive();
    }

    @Test
    @DisplayName("Tri-party Repo pledge injects central bank liquidity and restores regulatory buffer")
    void testCentralBankRepoRestoresLiquidity() {
        // Step 1: Prove deficit under stress
        LiquidityForecastResult beforeRepo = service.generateForecast(new BigDecimal("28000000.00"));
        assertThat(beforeRepo.isDeficitRiskDetected()).isTrue();

        // Step 2: Pledge $30M US 10Y Treasuries with 2% haircut at Central Bank window
        RepoCollateralOrder repo = service.executeRepoPledge("US_TREASURIES_10Y", new BigDecimal("30000000.00"), 2.0, 525.0);
        assertThat(repo.getCashLiquidityReceived().doubleValue()).isEqualTo(29400000.00);

        // Step 3: Regenerate forecast with active repo
        LiquidityForecastResult afterRepo = service.generateForecast(new BigDecimal("28000000.00"));
        assertThat(afterRepo.isDeficitRiskDetected()).isFalse();
        assertThat(afterRepo.getActiveRepoOrders()).hasSize(1);
    }
}
