package com.paypulse.payment.treasury.sweep;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TreasuryLiquiditySweepService {

    private static final Logger log = LoggerFactory.getLogger(TreasuryLiquiditySweepService.class);

    private static final BigDecimal BASELINE_STRESSED_OUTFLOW_30D = new BigDecimal("35000000.00"); // $35M Basel III Stressed Outflow
    private static final BigDecimal DAYS_IN_YEAR_360 = new BigDecimal("360");

    private BigDecimal totalTreasuryCapital;
    private BigDecimal operatingCash;
    private BigDecimal targetOperatingBuffer;
    private final Map<YieldInstrument, BigDecimal> instrumentAllocations = new ConcurrentHashMap<>();
    private final List<SweepExecutionResult> sweepAuditTrail = new CopyOnWriteArrayList<>();

    public TreasuryLiquiditySweepService() {
        resetToBaseline();
    }

    public synchronized void resetToBaseline() {
        this.totalTreasuryCapital = new BigDecimal("50000000.00"); // $50M Total Float
        this.targetOperatingBuffer = new BigDecimal("15000000.00"); // $15M Target Liquidity Buffer (30%)
        this.operatingCash = new BigDecimal("25000000.00"); // $25M Operating Cash ($10M surplus)

        instrumentAllocations.clear();
        instrumentAllocations.put(YieldInstrument.FED_ON_RRP, new BigDecimal("15000000.00"));
        instrumentAllocations.put(YieldInstrument.US_TBILL_4WEEK, new BigDecimal("7000000.00"));
        instrumentAllocations.put(YieldInstrument.GOVT_MMF_TRIPARTY, new BigDecimal("3000000.00"));

        sweepAuditTrail.clear();
        verifyConservationInvariant();
    }

    public synchronized TreasuryPortfolioSnapshot getSnapshot() {
        verifyConservationInvariant();

        BigDecimal surplus = operatingCash.subtract(targetOperatingBuffer);
        if (surplus.compareTo(BigDecimal.ZERO) < 0) {
            surplus = BigDecimal.ZERO;
        }

        BigDecimal totalYieldAssets = BigDecimal.ZERO;
        BigDecimal weightedYieldSum = BigDecimal.ZERO;
        BigDecimal dailyInterestSum = BigDecimal.ZERO;

        for (Map.Entry<YieldInstrument, BigDecimal> entry : instrumentAllocations.entrySet()) {
            YieldInstrument instrument = entry.getKey();
            BigDecimal balance = entry.getValue();
            totalYieldAssets = totalYieldAssets.add(balance);

            BigDecimal yieldBps = new BigDecimal(instrument.getAnnualizedYieldBps());
            weightedYieldSum = weightedYieldSum.add(balance.multiply(yieldBps));

            // Daily interest = (Balance * (yieldBps / 10000)) / 360
            BigDecimal dailyInterest = balance.multiply(yieldBps)
                .divide(new BigDecimal("10000"), 6, RoundingMode.HALF_UP)
                .divide(DAYS_IN_YEAR_360, 2, RoundingMode.HALF_UP);
            dailyInterestSum = dailyInterestSum.add(dailyInterest);
        }

        BigDecimal weightedAvgYieldBps = totalYieldAssets.compareTo(BigDecimal.ZERO) > 0
            ? weightedYieldSum.divide(totalYieldAssets, 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        BigDecimal annualInterest = dailyInterestSum.multiply(DAYS_IN_YEAR_360).setScale(2, RoundingMode.HALF_UP);

        // Basel III LCR = (HQLA / Stressed Outflows) * 100
        // HQLA = OperatingCash + ON_RRP + Govt_MMF + (0.95 * T-Bills)
        BigDecimal hqla = operatingCash
            .add(instrumentAllocations.getOrDefault(YieldInstrument.FED_ON_RRP, BigDecimal.ZERO))
            .add(instrumentAllocations.getOrDefault(YieldInstrument.GOVT_MMF_TRIPARTY, BigDecimal.ZERO))
            .add(instrumentAllocations.getOrDefault(YieldInstrument.US_TBILL_4WEEK, BigDecimal.ZERO).multiply(new BigDecimal("0.95")));

        BigDecimal lcrPercent = hqla.divide(BASELINE_STRESSED_OUTFLOW_30D, 4, RoundingMode.HALF_UP)
            .multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP);

        boolean isCompliant = lcrPercent.compareTo(new BigDecimal("100.00")) >= 0;

        return new TreasuryPortfolioSnapshot(
            totalTreasuryCapital,
            operatingCash,
            targetOperatingBuffer,
            surplus,
            Collections.unmodifiableMap(new EnumMap<>(instrumentAllocations)),
            totalYieldAssets,
            weightedAvgYieldBps,
            dailyInterestSum,
            annualInterest,
            lcrPercent,
            isCompliant,
            Instant.now()
        );
    }

    public synchronized SweepExecutionResult executeSweep(SweepExecutionRequest request) {
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Sweep amount must be strictly positive: " + amount);
        }

        YieldInstrument instrument = request.instrument();
        BigDecimal prevOperating = this.operatingCash;
        BigDecimal prevInstrument = instrumentAllocations.getOrDefault(instrument, BigDecimal.ZERO);

        BigDecimal newOperating;
        BigDecimal newInstrument;

        if (request.direction() == SweepDirection.SWEEP_INTO_YIELD) {
            if (operatingCash.compareTo(amount) < 0) {
                throw new IllegalStateException("Insufficient operating cash for sweep: Available " + operatingCash + ", Requested " + amount);
            }
            newOperating = operatingCash.subtract(amount);
            newInstrument = prevInstrument.add(amount);
        } else { // RECALL_TO_OPERATING
            if (prevInstrument.compareTo(amount) < 0) {
                throw new IllegalStateException("Insufficient instrument balance for recall: Available " + prevInstrument + ", Requested " + amount);
            }
            newOperating = operatingCash.add(amount);
            newInstrument = prevInstrument.subtract(amount);
        }

        this.operatingCash = newOperating;
        this.instrumentAllocations.put(instrument, newInstrument);
        verifyConservationInvariant();

        // Calculate daily interest delta
        BigDecimal yieldBps = new BigDecimal(instrument.getAnnualizedYieldBps());
        BigDecimal deltaDaily = amount.multiply(yieldBps)
            .divide(new BigDecimal("10000"), 6, RoundingMode.HALF_UP)
            .divide(DAYS_IN_YEAR_360, 2, RoundingMode.HALF_UP);
        if (request.direction() == SweepDirection.RECALL_TO_OPERATING) {
            deltaDaily = deltaDaily.negate();
        }

        TreasuryPortfolioSnapshot snapshot = getSnapshot();
        String sweepId = "swp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String batchRef = "FED_NY_TRIPARTY_" + System.currentTimeMillis();

        SweepExecutionResult result = new SweepExecutionResult(
            sweepId,
            instrument,
            request.direction(),
            amount,
            prevOperating,
            newOperating,
            prevInstrument,
            newInstrument,
            snapshot.baselIiiLcrPercent(),
            deltaDaily,
            "SETTLED",
            batchRef,
            Instant.now()
        );

        sweepAuditTrail.add(0, result);
        log.info("Treasury Sweep Settled: [Id: {} | Dir: {} | Inst: {} | Amt: {} | Oper: {} -> {} | LCR: {}%]",
            sweepId, request.direction(), instrument, amount, prevOperating, newOperating, snapshot.baselIiiLcrPercent());

        return result;
    }

    /**
     * Autonomous EOD Sweep: Sweeps all surplus operating cash above the target buffer into
     * highest-yielding government instruments (60% to 4-Week T-Bills, 40% to Fed ON RRP).
     */
    public synchronized List<SweepExecutionResult> executeAutomatedEodSweep() {
        BigDecimal surplus = operatingCash.subtract(targetOperatingBuffer);
        if (surplus.compareTo(BigDecimal.ZERO) <= 0) {
            return Collections.emptyList();
        }

        List<SweepExecutionResult> results = new ArrayList<>();

        // 60% into 4-Week US T-Bills (5.38% yield)
        BigDecimal tbillSweep = surplus.multiply(new BigDecimal("0.60")).setScale(2, RoundingMode.HALF_UP);
        if (tbillSweep.compareTo(BigDecimal.ZERO) > 0) {
            results.add(executeSweep(new SweepExecutionRequest(
                YieldInstrument.US_TBILL_4WEEK,
                SweepDirection.SWEEP_INTO_YIELD,
                tbillSweep,
                "Autonomous EOD Sweep: Optimal 4-Week T-Bill Yield (5.38%)"
            )));
        }

        // Remaining 40% into Fed Overnight Reverse Repo (5.30% yield)
        BigDecimal remainingSurplus = operatingCash.subtract(targetOperatingBuffer);
        if (remainingSurplus.compareTo(BigDecimal.ZERO) > 0) {
            results.add(executeSweep(new SweepExecutionRequest(
                YieldInstrument.FED_ON_RRP,
                SweepDirection.SWEEP_INTO_YIELD,
                remainingSurplus,
                "Autonomous EOD Sweep: Overnight Fed ON RRP Liquidity (5.30%)"
            )));
        }

        return results;
    }

    /**
     * Emergency Intraday Settlement Surge Simulation & Instant Recall:
     * Simulates an outbound settlement outflow (e.g. $12M), detects buffer deficit,
     * and automatically recalls required funds from ON RRP to prevent overdraft.
     */
    public synchronized SweepExecutionResult simulateEmergencySettlementSurgeAndRecall(BigDecimal surgeAmount) {
        BigDecimal surge = surgeAmount != null ? surgeAmount.setScale(2, RoundingMode.HALF_UP) : new BigDecimal("12000000.00");

        // Simulate instant operating debit
        if (operatingCash.compareTo(surge) < 0) {
            // Already severely stressed: recall everything from ON RRP
            BigDecimal onRrpBalance = instrumentAllocations.getOrDefault(YieldInstrument.FED_ON_RRP, BigDecimal.ZERO);
            BigDecimal needed = surge.subtract(operatingCash).add(targetOperatingBuffer);
            BigDecimal toRecall = needed.min(onRrpBalance);
            return executeSweep(new SweepExecutionRequest(
                YieldInstrument.FED_ON_RRP,
                SweepDirection.RECALL_TO_OPERATING,
                toRecall,
                "Emergency Intraday Liquidity Recall: Prevent Settlement Overdraft"
            ));
        }

        // Deduct surge from operating
        this.operatingCash = this.operatingCash.subtract(surge);
        this.totalTreasuryCapital = this.totalTreasuryCapital.subtract(surge);

        // Check if operating cash has fallen below target buffer
        if (this.operatingCash.compareTo(this.targetOperatingBuffer) < 0) {
            BigDecimal deficit = this.targetOperatingBuffer.subtract(this.operatingCash);
            BigDecimal onRrpBalance = instrumentAllocations.getOrDefault(YieldInstrument.FED_ON_RRP, BigDecimal.ZERO);
            BigDecimal recallAmount = deficit.min(onRrpBalance);

            SweepExecutionResult recallResult = executeSweep(new SweepExecutionRequest(
                YieldInstrument.FED_ON_RRP,
                SweepDirection.RECALL_TO_OPERATING,
                recallAmount,
                "Autonomous Intraday Recall: Replenish Target Operating Buffer following $" + surge + " Settlement Surge"
            ));

            return recallResult;
        }

        verifyConservationInvariant();
        return null;
    }

    public List<SweepExecutionResult> getHistory() {
        return new ArrayList<>(sweepAuditTrail);
    }

    private void verifyConservationInvariant() {
        BigDecimal sumInstruments = BigDecimal.ZERO;
        for (BigDecimal balance : instrumentAllocations.values()) {
            sumInstruments = sumInstruments.add(balance);
        }
        BigDecimal total = operatingCash.add(sumInstruments);
        if (total.compareTo(totalTreasuryCapital) != 0) {
            throw new IllegalStateException("Treasury conservation invariant violated: Operating (" 
                + operatingCash + ") + Instruments (" + sumInstruments + ") != Total (" + totalTreasuryCapital + ")");
        }
    }
}
