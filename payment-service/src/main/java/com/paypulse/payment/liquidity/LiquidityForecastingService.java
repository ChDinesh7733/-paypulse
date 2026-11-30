package com.paypulse.payment.liquidity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Algorithmic Intraday Liquidity Forecasting & Central Bank Collateral / Repo Engine.
 * Implements BCBS 248 metrics, confidence envelopes (p10/p90), and automated Tri-party Repo execution.
 */
@Service
public class LiquidityForecastingService {

    private static final Logger log = LoggerFactory.getLogger(LiquidityForecastingService.class);

    private static final BigDecimal DEFAULT_STARTING_BALANCE = new BigDecimal("45000000.00");
    private static final BigDecimal REGULATORY_BUFFER = new BigDecimal("15000000.00");

    private final List<RepoCollateralOrder> repoOrders = new ArrayList<>();

    public LiquidityForecastingService() {
    }

    /**
     * Generates a 10-hour intraday liquidity trajectory curve from 08:00 to 18:00 UTC.
     */
    public LiquidityForecastResult generateForecast(BigDecimal stressOutflowSurge) {
        BigDecimal balance = DEFAULT_STARTING_BALANCE;
        List<HourlyLiquiditySnapshot> snapshots = new ArrayList<>();

        // Incorporate any active repo orders into starting balance
        for (RepoCollateralOrder order : repoOrders) {
            if ("PLEDGED".equals(order.getStatus())) {
                balance = balance.add(order.getCashLiquidityReceived());
            }
        }

        BigDecimal peak = balance;
        BigDecimal trough = balance;
        boolean deficitDetected = false;
        String deficitHour = null;
        BigDecimal deficitShortfall = BigDecimal.ZERO;

        // Baseline profile: Hour, Inflows, Outflows, Market Event
        Object[][] hourlyProfile = {
            {"08:00", new BigDecimal("5000000.00"),  new BigDecimal("2000000.00"),  "Market Open & Liquidity Sourcing"},
            {"09:00", new BigDecimal("14500000.00"), new BigDecimal("8200000.00"),  "Tokyo & Asian Settlement Wave"},
            {"10:00", new BigDecimal("6000000.00"),  new BigDecimal("18400000.00"), "Corporate Payroll Execution"},
            {"11:30", new BigDecimal("22000000.00"), new BigDecimal("14000000.00"), "European SEPA & CHAPS Cutoff"},
            {"13:00", new BigDecimal("8500000.00"),  new BigDecimal("12000000.00"), "Mid-day FX Nostro Swaps"},
            {"14:30", new BigDecimal("16000000.00"), new BigDecimal("34500000.00"), "US Fedwire & CHIPS Opening Surge"},
            {"15:30", new BigDecimal("28000000.00"), new BigDecimal("9000000.00"),  "Afternoon Institutional Inflows"},
            {"16:30", new BigDecimal("12000000.00"), new BigDecimal("6500000.00"),  "Clearinghouse Netting Window"},
            {"17:30", new BigDecimal("5000000.00"),  new BigDecimal("2000000.00"),  "Central Bank Reserve Balancing"},
            {"18:00", new BigDecimal("1000000.00"),  new BigDecimal("1000000.00"),  "EOD Ledger Closing Reconciliation"}
        };

        for (Object[] row : hourlyProfile) {
            String hour = (String) row[0];
            BigDecimal in = (BigDecimal) row[1];
            BigDecimal out = (BigDecimal) row[2];
            String event = (String) row[3];

            // Apply stress outflow if injected at 14:30 surge
            if (stressOutflowSurge != null && "14:30".equals(hour)) {
                out = out.add(stressOutflowSurge);
            }

            balance = balance.add(in).subtract(out);
            if (balance.compareTo(peak) > 0) peak = balance;
            if (balance.compareTo(trough) < 0) trough = balance;

            BigDecimal p10 = balance.multiply(new BigDecimal("0.92")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal p90 = balance.multiply(new BigDecimal("1.08")).setScale(2, RoundingMode.HALF_UP);

            String status = "OPTIMAL";
            if (balance.compareTo(BigDecimal.ZERO) < 0) {
                status = "DEFICIT_BREACH";
                if (!deficitDetected) {
                    deficitDetected = true;
                    deficitHour = hour;
                    deficitShortfall = balance.abs();
                }
            } else if (balance.compareTo(REGULATORY_BUFFER) < 0) {
                status = "BUFFER_WARNING";
                if (!deficitDetected) {
                    deficitDetected = true;
                    deficitHour = hour;
                    deficitShortfall = REGULATORY_BUFFER.subtract(balance);
                }
            }

            snapshots.add(new HourlyLiquiditySnapshot(hour, in, out, balance, p10, p90, event, status));
        }

        double lcr = trough.compareTo(BigDecimal.ZERO) > 0 
                ? trough.divide(REGULATORY_BUFFER, 4, RoundingMode.HALF_UP).doubleValue() * 100.0 
                : 0.0;

        LiquidityForecastResult result = new LiquidityForecastResult();
        result.setForecastId("FCST-BCBS248-" + System.currentTimeMillis());
        result.setCalculatedAt(Instant.now());
        result.setStartingReserveBalance(DEFAULT_STARTING_BALANCE);
        result.setPeakProjectedBalance(peak);
        result.setTroughProjectedBalance(trough);
        result.setMinimumRegulatoryBuffer(REGULATORY_BUFFER);
        result.setLiquidityCoverageRatioPercent(lcr);
        result.setDeficitRiskDetected(deficitDetected);
        result.setProjectedDeficitHour(deficitHour);
        result.setProjectedDeficitAmount(deficitShortfall);
        result.setHourlySnapshots(snapshots);
        result.setActiveRepoOrders(new ArrayList<>(repoOrders));

        log.info("Liquidity Forecast Generated: Peak={}, Trough={}, LCR={}% (Deficit={})",
                peak, trough, lcr, deficitDetected);

        return result;
    }

    /**
     * Pledges collateral at Central Bank Repo Window to secure liquidity.
     */
    public RepoCollateralOrder executeRepoPledge(String collateralType, BigDecimal faceValue, double haircutPercent, double rateBps) {
        BigDecimal haircutFactor = BigDecimal.valueOf(1.0 - (haircutPercent / 100.0));
        BigDecimal cashBorrowed = faceValue.multiply(haircutFactor).setScale(2, RoundingMode.HALF_UP);

        String repoId = "REPO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RepoCollateralOrder order = new RepoCollateralOrder(repoId, collateralType, faceValue, haircutPercent, cashBorrowed, rateBps, 8);
        repoOrders.add(order);

        log.info("Repo Executed: Pledged {} {} face value, Received {} cash liquidity at {} bps",
                faceValue, collateralType, cashBorrowed, rateBps);

        return order;
    }

    public void clearRepoOrders() {
        repoOrders.clear();
    }
}
