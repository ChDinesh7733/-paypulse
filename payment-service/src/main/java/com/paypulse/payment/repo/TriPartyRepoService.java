package com.paypulse.payment.repo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Institutional Tri-Party Repurchase Agreement (Repo) & Collateral Optimization Clearing Engine.
 * Implements SIFMA / ICMA Global Master Repurchase Agreement (GMRA) standards,
 * ACT/360 daycount interest accrual, Basel III HQLA collateral haircuts,
 * daily mark-to-market variation margin calls, collateral top-ups, and atomic DvP maturity settlement.
 */
@Service
public class TriPartyRepoService {

    private static final Logger log = LoggerFactory.getLogger(TriPartyRepoService.class);
    private static final MathContext MC = new MathContext(12, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal DAYS_IN_YEAR = new BigDecimal("360.00");

    private final Map<String, RepoTradeRecord> trades = new ConcurrentHashMap<>();
    private final AtomicLong tradeCounter = new AtomicLong(1000);

    public TriPartyRepoService() {
        seedBaselineData();
    }

    public synchronized void seedBaselineData() {
        trades.clear();

        long now = System.currentTimeMillis();
        long dayMs = 86400_000L;

        // Trade 1: Citadel Global -> BlackRock MMF ($10,000,000 Term Repo, 7 Days @ 5.30%)
        List<CollateralItemInput> collateral1 = List.of(
                new CollateralItemInput("US912828ZG62", "US Treasury 4.25% 10Y", CollateralSecurityType.US_TREASURY_BOND_10Y, new BigDecimal("7000000.00"), new BigDecimal("98.50")),
                new CollateralItemInput("US912797HC12", "US Treasury Bill 3M", CollateralSecurityType.US_TREASURY_BILL, new BigDecimal("3500000.00"), new BigDecimal("99.20"))
        );
        bookTradeInternal("REPO-TRD-1001", "Citadel Global FX / Primary Dealer", "BlackRock Cash Management MMF",
                new BigDecimal("10000000.00"), new BigDecimal("5.30"), 7, now, now + 7 * dayMs, collateral1);

        // Trade 2: Two Sigma Treasury -> Vanguard Short-Term Reserves ($25,000,000 Term Repo, 30 Days @ 5.25%)
        List<CollateralItemInput> collateral2 = List.of(
                new CollateralItemInput("DE0001102580", "German Bund 2.60% 10Y", CollateralSecurityType.GERMAN_BUND, new BigDecimal("15000000.00"), new BigDecimal("101.40")),
                new CollateralItemInput("US912797HC12", "US Treasury Bill 3M", CollateralSecurityType.US_TREASURY_BILL, new BigDecimal("11000000.00"), new BigDecimal("99.20"))
        );
        bookTradeInternal("REPO-TRD-1002", "Two Sigma Systematic Treasury", "Vanguard Short-Term Reserves Fund",
                new BigDecimal("25000000.00"), new BigDecimal("5.25"), 30, now, now + 30 * dayMs, collateral2);

        log.info("Initialized Tri-Party Repo Engine: Seeded 2 institutional SIFMA GMRA trades ($35M total active repo funding).");
    }

    /**
     * Books a new institutional SIFMA GMRA Repurchase Agreement trade with pre-trade haircut validation.
     */
    public synchronized RepoTradeRecord bookTrade(BookRepoTradeRequest req) {
        if (req.cashAmountUsd() == null || req.cashAmountUsd().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Cash amount must be greater than zero");
        }
        if (req.termDays() <= 0) {
            throw new IllegalArgumentException("Term days must be at least 1 day");
        }

        String tradeId = "REPO-TRD-" + tradeCounter.incrementAndGet();
        long now = System.currentTimeMillis();
        long maturity = now + ((long) req.termDays() * 86400_000L);

        return bookTradeInternal(tradeId, req.borrowerParty(), req.lenderParty(),
                req.cashAmountUsd(), req.repoRatePercent(), req.termDays(), now, maturity, req.collateralList());
    }

    private RepoTradeRecord bookTradeInternal(
            String tradeId, String borrower, String lender, BigDecimal cash, BigDecimal repoRate,
            int termDays, long startDate, long maturityDate, List<CollateralItemInput> collateralInputs
    ) {
        // 1. Calculate ACT/360 Interest and Repurchase Price
        // Interest = Cash * (RepoRate / 100) * (TermDays / 360)
        BigDecimal interestRateFraction = repoRate.divide(HUNDRED, 8, RoundingMode.HALF_UP);
        BigDecimal termFraction = new BigDecimal(termDays).divide(DAYS_IN_YEAR, 8, RoundingMode.HALF_UP);
        BigDecimal accruedInterest = cash.multiply(interestRateFraction, MC).multiply(termFraction, MC).setScale(2, RoundingMode.HALF_UP);
        BigDecimal repurchasePrice = cash.add(accruedInterest).setScale(2, RoundingMode.HALF_UP);

        // 2. Build Collateral Basket & Haircuts
        List<PledgedCollateralItem> pledgedItems = new ArrayList<>();
        BigDecimal totalMarketValue = BigDecimal.ZERO;
        BigDecimal totalCVAH = BigDecimal.ZERO;

        for (CollateralItemInput item : collateralInputs) {
            BigDecimal haircut = getRegulatoryHaircutPercent(item.securityType());
            BigDecimal marketValue = item.nominalUnits().multiply(item.marketPrice().divide(HUNDRED, 6, RoundingMode.HALF_UP), MC).setScale(2, RoundingMode.HALF_UP);
            BigDecimal haircutMultiplier = BigDecimal.ONE.subtract(haircut.divide(HUNDRED, 6, RoundingMode.HALF_UP));
            BigDecimal cvah = marketValue.multiply(haircutMultiplier, MC).setScale(2, RoundingMode.HALF_UP);

            totalMarketValue = totalMarketValue.add(marketValue);
            totalCVAH = totalCVAH.add(cvah);

            pledgedItems.add(new PledgedCollateralItem(
                    item.isin(),
                    item.securityName(),
                    item.securityType(),
                    item.nominalUnits(),
                    item.marketPrice(),
                    haircut,
                    marketValue,
                    cvah
            ));
        }

        // 3. Pre-Trade Collateral Adequacy Validation
        if (totalCVAH.compareTo(cash) < 0) {
            throw new IllegalArgumentException("Insufficient collateral: Collateral Value After Haircut ($" + totalCVAH +
                    ") is less than borrowed cash principal ($" + cash + ")");
        }

        BigDecimal coverageRatio = totalCVAH.divide(cash, 4, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);

        RepoTradeRecord trade = new RepoTradeRecord(
                tradeId,
                borrower,
                lender,
                cash.setScale(2, RoundingMode.HALF_UP),
                repoRate.setScale(2, RoundingMode.HALF_UP),
                termDays,
                startDate,
                maturityDate,
                repurchasePrice,
                accruedInterest,
                pledgedItems,
                totalMarketValue.setScale(2, RoundingMode.HALF_UP),
                totalCVAH.setScale(2, RoundingMode.HALF_UP),
                coverageRatio,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                RepoTradeStatus.ACTIVE,
                null
        );

        trades.put(tradeId, trade);
        log.info("Booked SIFMA GMRA Repo Trade: [{} | {} -> {} | Cash: ${} | Rate: {}% | Term: {}d | CVAH: ${} (Coverage: {}%)]",
                tradeId, borrower, lender, cash, repoRate, termDays, totalCVAH, coverageRatio);

        return trade;
    }

    /**
     * Simulates a market price shock (e.g. bond yields spike, causing clean prices to fall) and evaluates GMRA Margin Calls.
     */
    public synchronized List<RepoTradeRecord> applyCollateralPriceShock(String isin, BigDecimal priceDropPercent) {
        List<RepoTradeRecord> affectedTrades = new ArrayList<>();

        for (Map.Entry<String, RepoTradeRecord> entry : trades.entrySet()) {
            RepoTradeRecord t = entry.getValue();
            if (t.status() == RepoTradeStatus.MATURED_SETTLED) continue;

            boolean containsIsin = false;
            List<PledgedCollateralItem> updatedCollateral = new ArrayList<>();
            BigDecimal newTotalMarketValue = BigDecimal.ZERO;
            BigDecimal newTotalCVAH = BigDecimal.ZERO;

            for (PledgedCollateralItem item : t.pledgedCollateral()) {
                if (item.isin().equalsIgnoreCase(isin)) {
                    containsIsin = true;
                    BigDecimal multiplier = BigDecimal.ONE.subtract(priceDropPercent.divide(HUNDRED, 6, RoundingMode.HALF_UP));
                    BigDecimal newPrice = item.marketPrice().multiply(multiplier, MC).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal newMarketValue = item.nominalUnits().multiply(newPrice.divide(HUNDRED, 6, RoundingMode.HALF_UP), MC).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal haircutMultiplier = BigDecimal.ONE.subtract(item.haircutPercent().divide(HUNDRED, 6, RoundingMode.HALF_UP));
                    BigDecimal newCvah = newMarketValue.multiply(haircutMultiplier, MC).setScale(2, RoundingMode.HALF_UP);

                    newTotalMarketValue = newTotalMarketValue.add(newMarketValue);
                    newTotalCVAH = newTotalCVAH.add(newCvah);

                    updatedCollateral.add(new PledgedCollateralItem(
                            item.isin(), item.securityName(), item.securityType(),
                            item.nominalUnits(), newPrice, item.haircutPercent(), newMarketValue, newCvah
                    ));
                } else {
                    newTotalMarketValue = newTotalMarketValue.add(item.marketValueUsd());
                    newTotalCVAH = newTotalCVAH.add(item.collateralValueAfterHaircutUsd());
                    updatedCollateral.add(item);
                }
            }

            if (containsIsin) {
                BigDecimal coverageRatio = newTotalCVAH.divide(t.cashAmountUsd(), 4, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
                RepoTradeStatus newStatus = newTotalCVAH.compareTo(t.cashAmountUsd()) < 0 ? RepoTradeStatus.MARGIN_CALL : RepoTradeStatus.ACTIVE;
                BigDecimal deficit = newStatus == RepoTradeStatus.MARGIN_CALL ? t.cashAmountUsd().subtract(newTotalCVAH) : BigDecimal.ZERO;

                RepoTradeRecord updated = new RepoTradeRecord(
                        t.tradeId(), t.borrowerParty(), t.lenderParty(), t.cashAmountUsd(),
                        t.repoRatePercent(), t.termDays(), t.startDateEpochMs(), t.maturityDateEpochMs(),
                        t.repurchasePriceUsd(), t.accruedInterestUsd(), updatedCollateral,
                        newTotalMarketValue.setScale(2, RoundingMode.HALF_UP),
                        newTotalCVAH.setScale(2, RoundingMode.HALF_UP),
                        coverageRatio,
                        deficit.setScale(2, RoundingMode.HALF_UP),
                        newStatus,
                        t.settledAtEpochMs()
                );

                trades.put(t.tradeId(), updated);
                affectedTrades.add(updated);

                if (newStatus == RepoTradeStatus.MARGIN_CALL) {
                    log.error("SIFMA GMRA VARIATION MARGIN CALL TRIGGERED: [{} | Deficit: ${} | Coverage: {}% | CVAH: ${} vs Cash: ${}]",
                            t.tradeId(), deficit, coverageRatio, newTotalCVAH, t.cashAmountUsd());
                }
            }
        }

        return affectedTrades;
    }

    /**
     * Pledges additional eligible collateral to cure an active GMRA variation margin call.
     */
    public synchronized RepoTradeRecord pledgeTopUpCollateral(MarginTopUpRequest req) {
        RepoTradeRecord trade = trades.get(req.tradeId());
        if (trade == null) {
            throw new IllegalArgumentException("Trade not found: " + req.tradeId());
        }

        CollateralItemInput topUp = req.additionalCollateral();
        BigDecimal haircut = getRegulatoryHaircutPercent(topUp.securityType());
        BigDecimal marketValue = topUp.nominalUnits().multiply(topUp.marketPrice().divide(HUNDRED, 6, RoundingMode.HALF_UP), MC).setScale(2, RoundingMode.HALF_UP);
        BigDecimal haircutMultiplier = BigDecimal.ONE.subtract(haircut.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        BigDecimal cvah = marketValue.multiply(haircutMultiplier, MC).setScale(2, RoundingMode.HALF_UP);

        List<PledgedCollateralItem> newCollateralList = new ArrayList<>(trade.pledgedCollateral());
        newCollateralList.add(new PledgedCollateralItem(
                topUp.isin(), topUp.securityName(), topUp.securityType(),
                topUp.nominalUnits(), topUp.marketPrice(), haircut, marketValue, cvah
        ));

        BigDecimal newTotalMarketValue = trade.totalCollateralMarketValueUsd().add(marketValue).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newTotalCVAH = trade.totalValueAfterHaircutUsd().add(cvah).setScale(2, RoundingMode.HALF_UP);

        BigDecimal coverageRatio = newTotalCVAH.divide(trade.cashAmountUsd(), 4, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
        RepoTradeStatus newStatus = newTotalCVAH.compareTo(trade.cashAmountUsd()) >= 0 ? RepoTradeStatus.ACTIVE : RepoTradeStatus.MARGIN_CALL;
        BigDecimal deficit = newStatus == RepoTradeStatus.MARGIN_CALL ? trade.cashAmountUsd().subtract(newTotalCVAH) : BigDecimal.ZERO;

        RepoTradeRecord curedTrade = new RepoTradeRecord(
                trade.tradeId(), trade.borrowerParty(), trade.lenderParty(), trade.cashAmountUsd(),
                trade.repoRatePercent(), trade.termDays(), trade.startDateEpochMs(), trade.maturityDateEpochMs(),
                trade.repurchasePriceUsd(), trade.accruedInterestUsd(), newCollateralList,
                newTotalMarketValue, newTotalCVAH, coverageRatio, deficit.setScale(2, RoundingMode.HALF_UP),
                newStatus, trade.settledAtEpochMs()
        );

        trades.put(trade.tradeId(), curedTrade);
        log.info("Collateral Top-Up Pledged: [{} | Added +${} CVAH | New Coverage: {}% | Status: {}]",
                trade.tradeId(), cvah, coverageRatio, newStatus);

        return curedTrade;
    }

    /**
     * Executes atomic Delivery-versus-Payment (DvP) maturity settlement:
     * Cash Repurchase Price debited, Collateral released back to borrower.
     */
    public synchronized RepoTradeRecord settleMaturity(String tradeId) {
        RepoTradeRecord trade = trades.get(tradeId);
        if (trade == null) {
            throw new IllegalArgumentException("Trade not found: " + tradeId);
        }
        if (trade.status() == RepoTradeStatus.MATURED_SETTLED) {
            throw new IllegalStateException("Trade is already settled: " + tradeId);
        }

        RepoTradeRecord settledTrade = new RepoTradeRecord(
                trade.tradeId(), trade.borrowerParty(), trade.lenderParty(), trade.cashAmountUsd(),
                trade.repoRatePercent(), trade.termDays(), trade.startDateEpochMs(), trade.maturityDateEpochMs(),
                trade.repurchasePriceUsd(), trade.accruedInterestUsd(), trade.pledgedCollateral(),
                trade.totalCollateralMarketValueUsd(), trade.totalValueAfterHaircutUsd(),
                trade.marginCoverageRatio(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                RepoTradeStatus.MATURED_SETTLED, System.currentTimeMillis()
        );

        trades.put(tradeId, settledTrade);
        log.info("Atomic DvP Repo Maturity Settlement Executed: [{} | Repaid Cash: ${} (Interest: ${}) | Collateral Released back to {}]",
                tradeId, trade.repurchasePriceUsd(), trade.accruedInterestUsd(), trade.borrowerParty());

        return settledTrade;
    }

    /**
     * Determines regulatory haircut percentage based on Basel III HQLA classification.
     */
    public static BigDecimal getRegulatoryHaircutPercent(CollateralSecurityType type) {
        return switch (type) {
            case US_TREASURY_BILL -> new BigDecimal("2.00");
            case US_TREASURY_BOND_10Y -> new BigDecimal("3.00");
            case GERMAN_BUND -> new BigDecimal("2.50");
            case AAA_CORPORATE_BOND -> new BigDecimal("6.00");
            case HIGH_YIELD_BOND -> new BigDecimal("12.00");
        };
    }

    public List<RepoTradeRecord> getAllTrades() {
        List<RepoTradeRecord> list = new ArrayList<>(trades.values());
        list.sort(Comparator.comparing(RepoTradeRecord::tradeId));
        return list;
    }

    public Optional<RepoTradeRecord> getTrade(String tradeId) {
        return Optional.ofNullable(trades.get(tradeId));
    }
}
