package com.paypulse.payment.risk;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PortfolioRiskServiceTest {

    private PortfolioRiskService riskService;

    @BeforeEach
    void setUp() {
        riskService = new PortfolioRiskService();
        riskService.setActiveScenario(StressScenario.BASELINE_NORMAL);
    }

    @Test
    @DisplayName("Parametric VaR correctly scales with confidence level (VaR 99% > VaR 95%)")
    void testParametricVarConfidenceLevels() {
        VarCalculationResult result = riskService.calculateRisk(StressScenario.BASELINE_NORMAL);

        assertThat(result).isNotNull();
        assertThat(result.portfolioValueUsd()).isEqualByComparingTo("100000000.00");
        assertThat(result.parametricVar99Usd()).isGreaterThan(result.parametricVar95Usd());

        // For $100M portfolio @ 12% vol: 95% VaR is ~$1.24M, 99% VaR is ~$1.76M
        assertThat(result.parametricVar95Usd()).isBetween(BigDecimal.valueOf(1100000), BigDecimal.valueOf(1400000));
        assertThat(result.parametricVar99Usd()).isBetween(BigDecimal.valueOf(1600000), BigDecimal.valueOf(1900000));
    }

    @Test
    @DisplayName("10,000-path Monte Carlo simulation converges and Expected Shortfall strictly exceeds VaR (CVaR > VaR)")
    void testMonteCarloAndExpectedShortfall() {
        VarCalculationResult result = riskService.calculateRisk(StressScenario.BASELINE_NORMAL);

        assertThat(result.monteCarloPathCount()).isEqualTo(10000);
        assertThat(result.monteCarloVar99Usd()).isGreaterThan(BigDecimal.ZERO);

        // Crucial financial risk invariant: Expected Shortfall (average loss in 1% tail) > 99% VaR threshold
        assertThat(result.expectedShortfallCvar99Usd()).isGreaterThan(result.monteCarloVar99Usd());

        // Monte Carlo VaR should be close to Parametric VaR (within 20% empirical tolerance)
        BigDecimal diff = result.monteCarloVar99Usd().subtract(result.parametricVar99Usd()).abs();
        assertThat(diff).isLessThan(BigDecimal.valueOf(350000));

        // Distribution sample has 100 points
        assertThat(result.simulatedPnlDistributionSample()).hasSize(100);
    }

    @Test
    @DisplayName("Basel III LCR and NSFR ratios meet regulatory requirements under normal baseline")
    void testBasel3LiquidityCompliance() {
        VarCalculationResult result = riskService.calculateRisk(StressScenario.BASELINE_NORMAL);

        // LCR = $120M HQLA / $85M Outflows = 141.18% >= 100%
        assertThat(result.lcrPercent()).isEqualByComparingTo("141.18");
        assertThat(result.isLcrCompliant()).isTrue();

        // NSFR = $140M ASF / $110M RSF = 127.27% >= 100%
        assertThat(result.nsfrPercent()).isEqualByComparingTo("127.27");
    }

    @Test
    @DisplayName("2023 SVB-style 42% deposit run induces Basel III LCR regulatory deficit (< 100%)")
    void testSvbDepositRunStressTest() {
        VarCalculationResult stressed = riskService.calculateRisk(StressScenario.SVB_2023_DEPOSIT_RUN);

        assertThat(stressed.scenario()).isEqualTo(StressScenario.SVB_2023_DEPOSIT_RUN);
        // Portfolio shocked by -18%
        assertThat(stressed.portfolioValueUsd()).isEqualByComparingTo("82000000.00");

        // LCR plunges below 100% regulatory threshold due to $42M emergency deposit outflow shock
        assertThat(stressed.lcrPercent()).isLessThan(BigDecimal.valueOf(100.00));
        assertThat(stressed.isLcrCompliant()).isFalse();

        // Volatility spiked to 30%, driving VaR higher
        assertThat(stressed.parametricVar99Usd()).isGreaterThan(BigDecimal.valueOf(3000000));
    }
}
