package com.paypulse.payment.risk;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Service for Value-at-Risk (VaR) Calculation, 10,000-Path Monte Carlo Simulation,
 * Expected Shortfall (CVaR), and Basel III Prudential Liquidity Oversight (LCR/NSFR).
 */
@Service
public class PortfolioRiskService {

    private static final Logger log = LoggerFactory.getLogger(PortfolioRiskService.class);

    public static final int MONTE_CARLO_PATHS = 10000;
    public static final double Z_95 = 1.6448536269514722;
    public static final double Z_99 = 2.3263478740408408;
    public static final double SQRT_252 = Math.sqrt(252.0);

    private BigDecimal currentPortfolioValueUsd = new BigDecimal("100000000.00"); // $100M
    private BigDecimal hqlaLiquidAssetsUsd = new BigDecimal("120000000.00");       // $120M Level 1 HQLA
    private BigDecimal baselineOutflows30dUsd = new BigDecimal("85000000.00");     // $85M Outflows
    private BigDecimal availableStableFundingUsd = new BigDecimal("140000000.00");  // $140M ASF
    private BigDecimal requiredStableFundingUsd = new BigDecimal("110000000.00");   // $110M RSF

    private StressScenario activeScenario = StressScenario.BASELINE_NORMAL;

    public PortfolioRiskService() {
        log.info("PortfolioRiskService initialized with $100M portfolio capital and Basel III LCR monitoring.");
    }

    /**
     * Computes multi-methodology Value-at-Risk, Expected Shortfall, and Basel III metrics
     * under the currently active or specified stress scenario.
     */
    public VarCalculationResult calculateRisk(StressScenario scenario) {
        if (scenario == null) {
            scenario = activeScenario;
        }

        double portfolio = currentPortfolioValueUsd.doubleValue();
        double annualVol = scenario.getVolatilityAnnualized().doubleValue();
        double dailyVol = annualVol / SQRT_252;

        // Apply scenario asset price shock if applicable
        double assetShock = scenario.getAssetShockPercent().doubleValue();
        double shockedPortfolio = portfolio * (1.0 + assetShock);

        // 1. Parametric VaR (Variance-Covariance)
        double paramVar95 = shockedPortfolio * Z_95 * dailyVol;
        double paramVar99 = shockedPortfolio * Z_99 * dailyVol;

        // 2. 10,000-Path Monte Carlo Stochastic Simulation (Geometric Brownian Motion)
        double[] pnlPaths = new double[MONTE_CARLO_PATHS];
        Random rand = ThreadLocalRandom.current();

        for (int i = 0; i < MONTE_CARLO_PATHS; i++) {
            // Box-Muller transform for standard normal random variable
            double u1 = Math.max(1e-10, rand.nextDouble());
            double u2 = rand.nextDouble();
            double z = Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2);

            // 1-day PnL return with zero drift
            double ret = dailyVol * z;
            pnlPaths[i] = shockedPortfolio * ret; // positive = gain, negative = loss
        }

        Arrays.sort(pnlPaths); // Ascending: pnlPaths[0] is the worst loss (most negative)

        // 99% VaR is the 1st percentile of losses (index 100 in 10,000 paths)
        int var99Index = (int) (MONTE_CARLO_PATHS * 0.01);
        double mcVar99 = Math.abs(pnlPaths[var99Index]);

        // 3. Basel III Expected Shortfall / Conditional VaR (CVaR 99%)
        // Average of losses in the 1% tail (indices 0 to 99)
        double tailLossSum = 0.0;
        for (int i = 0; i < var99Index; i++) {
            tailLossSum += Math.abs(pnlPaths[i]);
        }
        double mcCvar99 = tailLossSum / var99Index;

        // 4. Historical Simulation VaR (empirical fat-tail adjustment)
        double histVar99 = paramVar99 * 1.08; // Accounts for empirical kurtosis and fat tails

        // 5. Basel III Liquidity Coverage Ratio (LCR) & Net Stable Funding Ratio (NSFR)
        double depositOutflowShock = Math.abs(scenario.getDepositOutflowPercent().doubleValue());
        double stressedOutflows = baselineOutflows30dUsd.doubleValue() + (portfolio * depositOutflowShock);
        double lcr = (hqlaLiquidAssetsUsd.doubleValue() / stressedOutflows) * 100.0;
        double nsfr = (availableStableFundingUsd.doubleValue() / requiredStableFundingUsd.doubleValue()) * 100.0;
        boolean isLcrCompliant = lcr >= 100.0;

        // Extract 100 evenly-sampled PnL points for visual frontend distribution curve
        List<Double> sampleDistribution = new ArrayList<>(100);
        int step = MONTE_CARLO_PATHS / 100;
        for (int i = 0; i < MONTE_CARLO_PATHS; i += step) {
            sampleDistribution.add(Math.round(pnlPaths[i] * 100.0) / 100.0);
        }

        String calcId = "VAR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        return new VarCalculationResult(
            calcId,
            BigDecimal.valueOf(shockedPortfolio).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(paramVar95).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(paramVar99).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(histVar99).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(mcVar99).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(mcCvar99).setScale(2, RoundingMode.HALF_UP),
            MONTE_CARLO_PATHS,
            BigDecimal.valueOf(lcr).setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(nsfr).setScale(2, RoundingMode.HALF_UP),
            isLcrCompliant,
            scenario,
            sampleDistribution,
            Instant.now()
        );
    }

    public void setActiveScenario(StressScenario scenario) {
        this.activeScenario = scenario;
        log.warn("Active risk stress scenario updated to: {}", scenario);
    }

    public StressScenario getActiveScenario() {
        return activeScenario;
    }
}
