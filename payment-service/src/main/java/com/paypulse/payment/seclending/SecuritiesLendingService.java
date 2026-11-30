package com.paypulse.payment.seclending;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Institutional Securities Lending & Collateral Optimization Service (ISLA GMSLA).
 * Implements loan lifecycle management, mark-to-market variation margin,
 * automated T+2 recall & buy-in protocols, and Cheapest-to-Deliver (CTD) collateral optimization.
 */
@Service
public class SecuritiesLendingService {

    private static final Logger log = LoggerFactory.getLogger(SecuritiesLendingService.class);

    private final Map<String, SecuritiesLoanRecord> loanStore = new ConcurrentHashMap<>();
    private final AtomicLong loanSequence = new AtomicLong(1004L);

    private static final Map<String, String> INSTITUTION_NAMES = Map.of(
            "LND-CALPERS", "California Public Employees' Retirement System (CalPERS)",
            "LND-BLACKROCK", "BlackRock Institutional Trust Company, N.A.",
            "LND-NORGES", "Norges Bank Investment Management (GPFG)",
            "BRW-GOLDMAN", "Goldman Sachs International Prime Brokerage",
            "BRW-CITADEL", "Citadel Securities LLC",
            "BRW-MS", "Morgan Stanley & Co. International plc"
    );

    @PostConstruct
    public void init() {
        seedInitialLoans();
    }

    public synchronized void reset() {
        loanStore.clear();
        loanSequence.set(1004L);
        seedInitialLoans();
        log.info("Securities Lending Desk state successfully reset to initial baseline.");
    }

    private void seedInitialLoans() {
        LocalDate today = LocalDate.now();

        // 1. US 10Y Benchmark Treasury Note (General Collateral - 35 bps)
        loanStore.put("LOAN-1001", new SecuritiesLoanRecord(
                "LOAN-1001",
                "LND-CALPERS", INSTITUTION_NAMES.get("LND-CALPERS"),
                "BRW-GOLDMAN", INSTITUTION_NAMES.get("BRW-GOLDMAN"),
                "US912828ZG62", "US 10Y Benchmark Treasury Note 4.250%",
                500000L, new BigDecimal("100.00"),
                new BigDecimal("50000000.00"), new BigDecimal("51000000.00"),
                new BigDecimal("102.00"), new BigDecimal("35.00"),
                calculateAccruedFee(new BigDecimal("50000000.00"), new BigDecimal("35.00"), 14),
                SecuritiesLoanStatus.ACTIVE, today.minusDays(14), null,
                SecuritiesCollateralType.US_TREASURY_HQLA1
        ));

        // 2. Apple Inc. Common Stock (Equities General Collateral - 75 bps)
        loanStore.put("LOAN-1002", new SecuritiesLoanRecord(
                "LOAN-1002",
                "LND-BLACKROCK", INSTITUTION_NAMES.get("LND-BLACKROCK"),
                "BRW-CITADEL", INSTITUTION_NAMES.get("BRW-CITADEL"),
                "US0378331005", "Apple Inc. Common Stock (AAPL)",
                100000L, new BigDecimal("185.00"),
                new BigDecimal("18500000.00"), new BigDecimal("19425000.00"),
                new BigDecimal("105.00"), new BigDecimal("75.00"),
                calculateAccruedFee(new BigDecimal("18500000.00"), new BigDecimal("75.00"), 10),
                SecuritiesLoanStatus.ACTIVE, today.minusDays(10), null,
                SecuritiesCollateralType.CASH_USD
        ));

        // 3. German Bund 10Y Sovereign Bond (Sovereign HQLA1 - 28 bps)
        loanStore.put("LOAN-1003", new SecuritiesLoanRecord(
                "LOAN-1003",
                "LND-NORGES", INSTITUTION_NAMES.get("LND-NORGES"),
                "BRW-MS", INSTITUTION_NAMES.get("BRW-MS"),
                "DE0001102580", "German Bund 10Y Sovereign Bond 2.600%",
                250000L, new BigDecimal("100.00"),
                new BigDecimal("25000000.00"), new BigDecimal("25500000.00"),
                new BigDecimal("102.00"), new BigDecimal("28.00"),
                calculateAccruedFee(new BigDecimal("25000000.00"), new BigDecimal("28.00"), 7),
                SecuritiesLoanStatus.ACTIVE, today.minusDays(7), null,
                SecuritiesCollateralType.GERMAN_BUND_HQLA1
        ));

        // 4. NVIDIA Corporation (Hard-to-Borrow Warm Equity - 320 bps)
        loanStore.put("LOAN-1004", new SecuritiesLoanRecord(
                "LOAN-1004",
                "LND-BLACKROCK", INSTITUTION_NAMES.get("LND-BLACKROCK"),
                "BRW-GOLDMAN", INSTITUTION_NAMES.get("BRW-GOLDMAN"),
                "US67066G1040", "NVIDIA Corporation (NVDA) - Hard-to-Borrow",
                200000L, new BigDecimal("125.00"),
                new BigDecimal("25000000.00"), new BigDecimal("26250000.00"),
                new BigDecimal("105.00"), new BigDecimal("320.00"),
                calculateAccruedFee(new BigDecimal("25000000.00"), new BigDecimal("320.00"), 5),
                SecuritiesLoanStatus.ACTIVE, today.minusDays(5), null,
                SecuritiesCollateralType.EQUITY_BASKET
        ));
    }

    public Collection<SecuritiesLoanRecord> getLoans() {
        return loanStore.values();
    }

    public SecuritiesLoanRecord getLoan(String loanId) {
        SecuritiesLoanRecord loan = loanStore.get(loanId);
        if (loan == null) {
            throw new IllegalArgumentException("Unknown securities loan ID: " + loanId);
        }
        return loan;
    }

    /**
     * Books a new institutional securities loan under GMSLA terms.
     */
    public synchronized SecuritiesLoanRecord bookLoan(BookSecuritiesLoanRequest request) {
        if (request.quantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be strictly positive");
        }
        if (request.marketPriceUsd() == null || request.marketPriceUsd().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Market price must be strictly positive");
        }

        BigDecimal notional = request.marketPriceUsd().multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal targetRatio = request.targetCollateralRatio() != null
                ? request.targetCollateralRatio()
                : (request.collateralType() == SecuritiesCollateralType.CASH_USD || request.collateralType() == SecuritiesCollateralType.EQUITY_BASKET
                        ? new BigDecimal("105.00")
                        : new BigDecimal("102.00"));

        BigDecimal collateralPledged = notional.multiply(targetRatio)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        String id = request.loanId() != null && !request.loanId().isBlank()
                ? request.loanId()
                : "LOAN-" + loanSequence.incrementAndGet();

        String lenderName = INSTITUTION_NAMES.getOrDefault(request.lenderId(), request.lenderId());
        String borrowerName = INSTITUTION_NAMES.getOrDefault(request.borrowerId(), request.borrowerId());

        SecuritiesLoanRecord record = new SecuritiesLoanRecord(
                id,
                request.lenderId(), lenderName,
                request.borrowerId(), borrowerName,
                request.isin(), request.securityName(),
                request.quantity(), request.marketPriceUsd().setScale(2, RoundingMode.HALF_UP),
                notional, collateralPledged, targetRatio,
                request.borrowFeeBps() != null ? request.borrowFeeBps() : new BigDecimal("50.00"),
                BigDecimal.ZERO,
                SecuritiesLoanStatus.ACTIVE,
                LocalDate.now(), null,
                request.collateralType() != null ? request.collateralType() : SecuritiesCollateralType.US_TREASURY_HQLA1
        );

        loanStore.put(id, record);
        log.info("Booked institutional securities loan {} for {} (${} notional)", id, request.securityName(), notional);
        return record;
    }

    /**
     * Algorithmic Cheapest-to-Deliver (CTD) Collateral Optimizer.
     * Minimizes annual opportunity cost bps while satisfying required collateralization
     * and preserving Tier-1 HQLA buffers if specified.
     */
    public CollateralOptimizationResult optimizeCollateral(CollateralOptimizationRequest request) {
        if (request.requiredCollateralUsd() == null || request.requiredCollateralUsd().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Required collateral amount must be strictly positive");
        }

        BigDecimal target = request.requiredCollateralUsd();
        List<CollateralPledgeAllocation> allocations = new ArrayList<>();
        BigDecimal accumulatedEffective = BigDecimal.ZERO;
        BigDecimal weightedCostAccumulator = BigDecimal.ZERO;
        BigDecimal level1HqlaPreserved = BigDecimal.ZERO;

        if (request.preserveLevel1Hqla()) {
            // Strategy: Preserve Level 1 HQLA (US Treasuries & Bunds) for LCR liquidity ratios
            // 1. Allocate IG Corporate Bonds (Level 2A - 8% haircut, 95 bps cost) up to 50%
            BigDecimal corpEffectiveNeed = target.multiply(new BigDecimal("0.50"));
            BigDecimal corpHaircut = SecuritiesCollateralType.IG_CORP_BOND_HQLA2A.getHaircutPercent();
            BigDecimal corpMultiplier = BigDecimal.ONE.subtract(corpHaircut.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
            BigDecimal corpFace = corpEffectiveNeed.divide(corpMultiplier, 2, RoundingMode.HALF_UP);
            allocations.add(new CollateralPledgeAllocation(
                    SecuritiesCollateralType.IG_CORP_BOND_HQLA2A,
                    corpFace, corpHaircut, corpEffectiveNeed.setScale(2, RoundingMode.HALF_UP),
                    SecuritiesCollateralType.IG_CORP_BOND_HQLA2A.getAnnualOpportunityCostBps()
            ));
            accumulatedEffective = accumulatedEffective.add(corpEffectiveNeed);
            weightedCostAccumulator = weightedCostAccumulator.add(corpEffectiveNeed.multiply(BigDecimal.valueOf(SecuritiesCollateralType.IG_CORP_BOND_HQLA2A.getAnnualOpportunityCostBps())));

            // 2. Allocate Main Index Equity Basket (15% haircut, 180 bps cost) for remaining 50%
            BigDecimal equityEffectiveNeed = target.subtract(accumulatedEffective);
            BigDecimal eqHaircut = SecuritiesCollateralType.EQUITY_BASKET.getHaircutPercent();
            BigDecimal eqMultiplier = BigDecimal.ONE.subtract(eqHaircut.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
            BigDecimal eqFace = equityEffectiveNeed.divide(eqMultiplier, 2, RoundingMode.HALF_UP);
            allocations.add(new CollateralPledgeAllocation(
                    SecuritiesCollateralType.EQUITY_BASKET,
                    eqFace, eqHaircut, equityEffectiveNeed.setScale(2, RoundingMode.HALF_UP),
                    SecuritiesCollateralType.EQUITY_BASKET.getAnnualOpportunityCostBps()
            ));
            accumulatedEffective = accumulatedEffective.add(equityEffectiveNeed);
            weightedCostAccumulator = weightedCostAccumulator.add(equityEffectiveNeed.multiply(BigDecimal.valueOf(SecuritiesCollateralType.EQUITY_BASKET.getAnnualOpportunityCostBps())));

            // Level 1 Treasuries 100% preserved
            level1HqlaPreserved = target;
        } else {
            // Strategy: Pure Cheapest-to-Deliver (CTD) - Pledge lowest opportunity cost first
            // US Treasury Level 1 (45 bps cost, 2% haircut)
            BigDecimal ustHaircut = SecuritiesCollateralType.US_TREASURY_HQLA1.getHaircutPercent();
            BigDecimal ustMultiplier = BigDecimal.ONE.subtract(ustHaircut.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
            BigDecimal ustFace = target.divide(ustMultiplier, 2, RoundingMode.HALF_UP);
            allocations.add(new CollateralPledgeAllocation(
                    SecuritiesCollateralType.US_TREASURY_HQLA1,
                    ustFace, ustHaircut, target.setScale(2, RoundingMode.HALF_UP),
                    SecuritiesCollateralType.US_TREASURY_HQLA1.getAnnualOpportunityCostBps()
            ));
            accumulatedEffective = target;
            weightedCostAccumulator = target.multiply(BigDecimal.valueOf(SecuritiesCollateralType.US_TREASURY_HQLA1.getAnnualOpportunityCostBps()));
        }

        BigDecimal weightedBps = weightedCostAccumulator.divide(accumulatedEffective, 1, RoundingMode.HALF_UP);

        String strategy = request.preserveLevel1Hqla()
                ? "OPTIMIZED_HQLA_PRESERVATION: Level 1 Sovereign debt preserved for Basel III LCR. Substituted with Corporate Level 2A & Equities."
                : "OPTIMIZED_CHEAPEST_TO_DELIVER: Allocated lowest opportunity cost US Treasury Level 1 debt (45 bps cost).";

        return new CollateralOptimizationResult(
                target.setScale(2, RoundingMode.HALF_UP),
                accumulatedEffective.setScale(2, RoundingMode.HALF_UP),
                weightedBps,
                level1HqlaPreserved.setScale(2, RoundingMode.HALF_UP),
                allocations,
                "OPTIMAL_SOLVED",
                strategy
        );
    }

    /**
     * Issues an automated securities recall notice under ISLA standard T+2 terms.
     */
    public synchronized SecuritiesLoanRecord recallLoan(String loanId) {
        SecuritiesLoanRecord loan = getLoan(loanId);
        if (loan.status() != SecuritiesLoanStatus.ACTIVE && loan.status() != SecuritiesLoanStatus.MARGIN_CALLED) {
            throw new IllegalStateException("Only active or margin called loans can be recalled. Current: " + loan.status());
        }

        LocalDate recallDue = LocalDate.now().plusDays(2);
        SecuritiesLoanRecord recalled = new SecuritiesLoanRecord(
                loan.loanId(), loan.lenderId(), loan.lenderName(),
                loan.borrowerId(), loan.borrowerName(),
                loan.isin(), loan.securityName(),
                loan.quantity(), loan.marketPriceUsd(),
                loan.notionalValueUsd(), loan.collateralPledgedUsd(),
                loan.collateralRatioPercent(), loan.borrowFeeBps(),
                loan.accruedFeeUsd(),
                SecuritiesLoanStatus.RECALLED,
                loan.loanDate(), recallDue,
                loan.collateralType()
        );

        loanStore.put(loanId, recalled);
        log.info("Issued automated recall notice for loan {} | Due: {}", loanId, recallDue);
        return recalled;
    }

    /**
     * Executes DvP return of securities, releases pledged collateral, and finalizes borrow fee.
     */
    public synchronized SecuritiesLoanRecord returnSecurities(String loanId) {
        SecuritiesLoanRecord loan = getLoan(loanId);
        if (loan.status() == SecuritiesLoanStatus.TERMINATED_RETURNED || loan.status() == SecuritiesLoanStatus.BUY_IN_DEFAULT) {
            throw new IllegalStateException("Loan has already terminated with status: " + loan.status());
        }

        long daysElapsed = Math.max(1, ChronoUnit.DAYS.between(loan.loanDate(), LocalDate.now()));
        BigDecimal finalFee = calculateAccruedFee(loan.notionalValueUsd(), loan.borrowFeeBps(), daysElapsed);

        SecuritiesLoanRecord returned = new SecuritiesLoanRecord(
                loan.loanId(), loan.lenderId(), loan.lenderName(),
                loan.borrowerId(), loan.borrowerName(),
                loan.isin(), loan.securityName(),
                loan.quantity(), loan.marketPriceUsd(),
                loan.notionalValueUsd(), loan.collateralPledgedUsd(),
                loan.collateralRatioPercent(), loan.borrowFeeBps(),
                finalFee,
                SecuritiesLoanStatus.TERMINATED_RETURNED,
                loan.loanDate(), loan.recallDueDate(),
                loan.collateralType()
        );

        loanStore.put(loanId, returned);
        log.info("Securities loan {} successfully settled via DvP return. Final Fee: ${}", loanId, finalFee);
        return returned;
    }

    /**
     * Daily Mark-to-Market revaluation. If collateral ratio falls below 102.0%, issues margin call.
     */
    public synchronized List<SecuritiesLoanRecord> applyMarketPriceShock(String isin, BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price must be strictly positive");
        }

        List<SecuritiesLoanRecord> updatedList = new ArrayList<>();

        for (SecuritiesLoanRecord loan : loanStore.values()) {
            if (loan.isin().equalsIgnoreCase(isin) && (loan.status() == SecuritiesLoanStatus.ACTIVE || loan.status() == SecuritiesLoanStatus.MARGIN_CALLED)) {
                BigDecimal newNotional = newPrice.multiply(BigDecimal.valueOf(loan.quantity())).setScale(2, RoundingMode.HALF_UP);
                BigDecimal newRatio = loan.collateralPledgedUsd().divide(newNotional, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

                SecuritiesLoanStatus newStatus = newRatio.compareTo(new BigDecimal("102.00")) < 0
                        ? SecuritiesLoanStatus.MARGIN_CALLED
                        : SecuritiesLoanStatus.ACTIVE;

                SecuritiesLoanRecord updated = new SecuritiesLoanRecord(
                        loan.loanId(), loan.lenderId(), loan.lenderName(),
                        loan.borrowerId(), loan.borrowerName(),
                        loan.isin(), loan.securityName(),
                        loan.quantity(), newPrice.setScale(2, RoundingMode.HALF_UP),
                        newNotional, loan.collateralPledgedUsd(),
                        newRatio, loan.borrowFeeBps(),
                        loan.accruedFeeUsd(),
                        newStatus,
                        loan.loanDate(), loan.recallDueDate(),
                        loan.collateralType()
                );
                loanStore.put(loan.loanId(), updated);
                updatedList.add(updated);

                if (newStatus == SecuritiesLoanStatus.MARGIN_CALLED) {
                    log.warn("MARGIN CALL issued for loan {}! Collateral ratio dropped to {}%", loan.loanId(), newRatio);
                }
            }
        }
        return updatedList;
    }

    /**
     * Executes open-market buy-in default procedure when borrower fails to return securities on T+2.
     */
    public synchronized SecuritiesLoanRecord executeBuyIn(String loanId) {
        SecuritiesLoanRecord loan = getLoan(loanId);
        if (loan.status() != SecuritiesLoanStatus.RECALLED) {
            throw new IllegalStateException("Buy-in can only be executed on recalled loans. Current status: " + loan.status());
        }

        // Add 200 bps penalty indemnity to accrued fee
        BigDecimal penaltyFee = loan.notionalValueUsd().multiply(new BigDecimal("0.0200")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAccrued = loan.accruedFeeUsd().add(penaltyFee);

        SecuritiesLoanRecord buyIn = new SecuritiesLoanRecord(
                loan.loanId(), loan.lenderId(), loan.lenderName(),
                loan.borrowerId(), loan.borrowerName(),
                loan.isin(), loan.securityName(),
                loan.quantity(), loan.marketPriceUsd(),
                loan.notionalValueUsd(), loan.collateralPledgedUsd(),
                loan.collateralRatioPercent(), loan.borrowFeeBps(),
                totalAccrued,
                SecuritiesLoanStatus.BUY_IN_DEFAULT,
                loan.loanDate(), loan.recallDueDate(),
                loan.collateralType()
        );

        loanStore.put(loanId, buyIn);
        log.error("BUY-IN DEFAULT executed for loan {}! Collateral seized & borrower charged indemnity penalty ${}", loanId, penaltyFee);
        return buyIn;
    }

    public static BigDecimal calculateAccruedFee(BigDecimal notional, BigDecimal feeBps, long daysElapsed) {
        if (daysElapsed <= 0) return BigDecimal.ZERO;
        BigDecimal annualRate = feeBps.divide(BigDecimal.valueOf(10000), 8, RoundingMode.HALF_UP);
        BigDecimal dayFraction = BigDecimal.valueOf(daysElapsed).divide(BigDecimal.valueOf(360), 8, RoundingMode.HALF_UP);
        return notional.multiply(annualRate).multiply(dayFraction).setScale(2, RoundingMode.HALF_UP);
    }

    public Map<String, Object> getDeskStats() {
        BigDecimal totalNotional = BigDecimal.ZERO;
        BigDecimal totalCollateral = BigDecimal.ZERO;
        BigDecimal feeBpsSum = BigDecimal.ZERO;
        int activeCount = 0;
        int recallCount = 0;

        for (SecuritiesLoanRecord loan : loanStore.values()) {
            if (loan.status() == SecuritiesLoanStatus.ACTIVE || loan.status() == SecuritiesLoanStatus.MARGIN_CALLED || loan.status() == SecuritiesLoanStatus.RECALLED) {
                totalNotional = totalNotional.add(loan.notionalValueUsd());
                totalCollateral = totalCollateral.add(loan.collateralPledgedUsd());
                feeBpsSum = feeBpsSum.add(loan.borrowFeeBps());
                activeCount++;
                if (loan.status() == SecuritiesLoanStatus.RECALLED) {
                    recallCount++;
                }
            }
        }

        BigDecimal avgFee = activeCount > 0 ? feeBpsSum.divide(BigDecimal.valueOf(activeCount), 1, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalLoanedNotionalUsd", totalNotional);
        stats.put("totalCollateralUnderCustodyUsd", totalCollateral);
        stats.put("averageBorrowFeeBps", avgFee);
        stats.put("activeLoansCount", activeCount);
        stats.put("recalledLoansCount", recallCount);
        stats.put("totalLoansManaged", loanStore.size());
        return stats;
    }
}
