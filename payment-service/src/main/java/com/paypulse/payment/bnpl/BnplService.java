package com.paypulse.payment.bnpl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class BnplService {

    private static final Logger log = LoggerFactory.getLogger(BnplService.class);

    private static final BigDecimal MERCHANT_TAKE_RATE_PCT = new BigDecimal("0.0299"); // 2.99%
    private static final BigDecimal MERCHANT_FLAT_FEE = new BigDecimal("0.30"); // $0.30
    private static final BigDecimal STANDARD_LATE_FEE = new BigDecimal("7.00"); // $7.00

    private final Map<String, BnplLoanRecord> loanStore = new ConcurrentHashMap<>();
    private final List<BnplLoanRecord> auditHistory = new CopyOnWriteArrayList<>();

    public BnplService() {
        seedInitialLoans();
    }

    public synchronized void seedInitialLoans() {
        loanStore.clear();
        auditHistory.clear();

        LocalDate today = LocalDate.now();
        Instant now = Instant.now();

        // Seed 1: Apple iPhone 15 Pro - Pay in 4 (0% APR)
        // Purchase $1,200.00 -> Down payment $300.00 paid, Tranche 2 $300.00 paid, Tranche 3 & 4 scheduled
        String loan1Id = "BNPL-2026-US-8841";
        BigDecimal purchase1 = new BigDecimal("1200.00");
        BigDecimal down1 = new BigDecimal("300.00");
        BigDecimal trancheAmt1 = new BigDecimal("300.00");

        List<BnplTrancheSchedule> tranches1 = List.of(
            new BnplTrancheSchedule(1, down1, BigDecimal.ZERO, BigDecimal.ZERO, down1, down1, today.minusDays(28), now.minusSeconds(2419200), BnplTrancheStatus.PAID, 0),
            new BnplTrancheSchedule(2, trancheAmt1, BigDecimal.ZERO, BigDecimal.ZERO, trancheAmt1, trancheAmt1, today.minusDays(14), now.minusSeconds(1209600), BnplTrancheStatus.PAID, 0),
            new BnplTrancheSchedule(3, trancheAmt1, BigDecimal.ZERO, BigDecimal.ZERO, trancheAmt1, BigDecimal.ZERO, today.plusDays(1), null, BnplTrancheStatus.SCHEDULED, 0),
            new BnplTrancheSchedule(4, trancheAmt1, BigDecimal.ZERO, BigDecimal.ZERO, trancheAmt1, BigDecimal.ZERO, today.plusDays(15), null, BnplTrancheStatus.SCHEDULED, 0)
        );

        BigDecimal mFee1 = purchase1.multiply(MERCHANT_TAKE_RATE_PCT).setScale(2, RoundingMode.HALF_UP).add(MERCHANT_FLAT_FEE);
        BigDecimal mDisbursed1 = purchase1.subtract(mFee1);

        BnplLoanRecord loan1 = new BnplLoanRecord(
            loan1Id, "CUST-9011", "Elena Rostova", "elena.rostova@techcorp.io",
            "MERCH-APPLE-01", "Apple Store Manhattan", purchase1, down1, mDisbursed1, mFee1,
            new BigDecimal("900.00"), BigDecimal.ZERO, BigDecimal.ZERO, purchase1,
            new BigDecimal("600.00"), new BigDecimal("600.00"), BnplLoanPlanType.PAY_IN_4,
            BnplLoanStatus.ACTIVE, 745, new BigDecimal("18.5"), tranches1,
            now.minusSeconds(2419200), now.plusSeconds(1296000)
        );
        registerLoan(loan1);

        // Seed 2: Herman Miller Ergonomic Desk Chair - 6-Month Financing (14.99% APR)
        // Purchase $1,500.00 -> 10% Down $150.00, Financed $1,350.00
        String loan2Id = "BNPL-2026-US-4429";
        BigDecimal purchase2 = new BigDecimal("1500.00");
        BigDecimal down2 = new BigDecimal("150.00");
        BigDecimal financed2 = purchase2.subtract(down2);
        BigDecimal mFee2 = purchase2.multiply(MERCHANT_TAKE_RATE_PCT).setScale(2, RoundingMode.HALF_UP).add(MERCHANT_FLAT_FEE);
        BigDecimal mDisbursed2 = purchase2.subtract(mFee2);

        // Monthly payment for $1350 @ 14.99% for 6 months
        // r = 0.1499 / 12 = 0.01249167
        // Monthly payment ~ $235.00
        BigDecimal monthly2 = new BigDecimal("235.00");
        BigDecimal totalInterest2 = monthly2.multiply(new BigDecimal(6)).subtract(financed2);
        BigDecimal totalRepayable2 = down2.add(financed2).add(totalInterest2);

        List<BnplTrancheSchedule> tranches2 = List.of(
            new BnplTrancheSchedule(1, down2, BigDecimal.ZERO, BigDecimal.ZERO, down2, down2, today.minusDays(60), now.minusSeconds(5184000), BnplTrancheStatus.PAID, 0),
            new BnplTrancheSchedule(2, new BigDecimal("218.14"), new BigDecimal("16.86"), BigDecimal.ZERO, monthly2, monthly2, today.minusDays(30), now.minusSeconds(2592000), BnplTrancheStatus.PAID, 0),
            new BnplTrancheSchedule(3, new BigDecimal("220.86"), new BigDecimal("14.14"), BigDecimal.ZERO, monthly2, BigDecimal.ZERO, today.plusDays(1), null, BnplTrancheStatus.SCHEDULED, 0),
            new BnplTrancheSchedule(4, new BigDecimal("223.62"), new BigDecimal("11.38"), BigDecimal.ZERO, monthly2, BigDecimal.ZERO, today.plusDays(31), null, BnplTrancheStatus.SCHEDULED, 0),
            new BnplTrancheSchedule(5, new BigDecimal("226.42"), new BigDecimal("8.58"), BigDecimal.ZERO, monthly2, BigDecimal.ZERO, today.plusDays(61), null, BnplTrancheStatus.SCHEDULED, 0),
            new BnplTrancheSchedule(6, new BigDecimal("260.96"), new BigDecimal("5.74"), BigDecimal.ZERO, monthly2, BigDecimal.ZERO, today.plusDays(91), null, BnplTrancheStatus.SCHEDULED, 0)
        );

        BnplLoanRecord loan2 = new BnplLoanRecord(
            loan2Id, "CUST-4432", "Marcus Vance", "marcus.vance@fintechcapital.com",
            "MERCH-DESIGN-88", "Design Within Reach Flagship", purchase2, down2, mDisbursed2, mFee2,
            financed2, new BigDecimal("14.99"), totalInterest2, totalRepayable2,
            down2.add(monthly2), totalRepayable2.subtract(down2.add(monthly2)), BnplLoanPlanType.MONTHLY_6_MONTHS,
            BnplLoanStatus.ACTIVE, 710, new BigDecimal("26.4"), tranches2,
            now.minusSeconds(5184000), now.plusSeconds(7776000)
        );
        registerLoan(loan2);

        // Seed 3: Sony Bravia OLED 65" TV - Delinquent Loan in Active Dunning Waterfall
        // Purchase $2,400.00 Pay-in-4 -> Tranche 2 is OVERDUE with 2 dunning attempts and late fee applied
        String loan3Id = "BNPL-2026-US-1092";
        BigDecimal purchase3 = new BigDecimal("2400.00");
        BigDecimal down3 = new BigDecimal("600.00");
        BigDecimal trancheAmt3 = new BigDecimal("600.00");
        BigDecimal mFee3 = purchase3.multiply(MERCHANT_TAKE_RATE_PCT).setScale(2, RoundingMode.HALF_UP).add(MERCHANT_FLAT_FEE);
        BigDecimal mDisbursed3 = purchase3.subtract(mFee3);

        List<BnplTrancheSchedule> tranches3 = List.of(
            new BnplTrancheSchedule(1, down3, BigDecimal.ZERO, BigDecimal.ZERO, down3, down3, today.minusDays(42), now.minusSeconds(3628800), BnplTrancheStatus.PAID, 0),
            new BnplTrancheSchedule(2, trancheAmt3, BigDecimal.ZERO, STANDARD_LATE_FEE, trancheAmt3.add(STANDARD_LATE_FEE), BigDecimal.ZERO, today.minusDays(14), null, BnplTrancheStatus.DUNNING_RETRY, 2),
            new BnplTrancheSchedule(3, trancheAmt3, BigDecimal.ZERO, BigDecimal.ZERO, trancheAmt3, BigDecimal.ZERO, today.plusDays(1), null, BnplTrancheStatus.SCHEDULED, 0),
            new BnplTrancheSchedule(4, trancheAmt3, BigDecimal.ZERO, BigDecimal.ZERO, trancheAmt3, BigDecimal.ZERO, today.plusDays(15), null, BnplTrancheStatus.SCHEDULED, 0)
        );

        BnplLoanRecord loan3 = new BnplLoanRecord(
            loan3Id, "CUST-7721", "Julian Sterling", "j.sterling@delinquent-test.org",
            "MERCH-BESTBUY-04", "Best Buy Electronics", purchase3, down3, mDisbursed3, mFee3,
            new BigDecimal("1800.00"), BigDecimal.ZERO, BigDecimal.ZERO, purchase3.add(STANDARD_LATE_FEE),
            down3, purchase3.add(STANDARD_LATE_FEE).subtract(down3), BnplLoanPlanType.PAY_IN_4,
            BnplLoanStatus.DELINQUENT, 615, new BigDecimal("68.2"), tranches3,
            now.minusSeconds(3628800), now.plusSeconds(1296000)
        );
        registerLoan(loan3);

        log.info("Seeded 3 baseline BNPL loans (Active, Amortized, and Delinquent Waterfall)");
    }

    private void registerLoan(BnplLoanRecord record) {
        loanStore.put(record.loanId(), record);
        auditHistory.add(0, record);
    }

    public List<BnplLoanRecord> getAllLoans() {
        return new ArrayList<>(loanStore.values());
    }

    public Optional<BnplLoanRecord> getLoanById(String loanId) {
        return Optional.ofNullable(loanStore.get(loanId));
    }

    /**
     * Executes real-time automated credit underwriting with Debt-to-Income (DTI) and risk score evaluation.
     */
    public BnplUnderwritingResult underwriteCustomer(BnplUnderwritingRequest request) {
        BigDecimal income = request.monthlyIncome();
        BigDecimal debt = request.monthlyExistingDebt();
        int creditScore = request.selfReportedCreditScore();

        if (income == null || income.compareTo(BigDecimal.ZERO) <= 0) {
            return new BnplUnderwritingResult(false, BigDecimal.ZERO, new BigDecimal("95.0"), "HIGH_RISK", BigDecimal.ZERO, "Monthly income cannot be zero or negative");
        }

        // Calculate DTI ratio: (debt / income) * 100
        BigDecimal dti = debt.divide(income, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP);

        // Policy rule 1: Minimum Credit Score 580
        if (creditScore < 580) {
            return new BnplUnderwritingResult(false, BigDecimal.ZERO, new BigDecimal("88.0"), "SUBPRIME", dti, "Credit score " + creditScore + " below minimum 580 underwriting floor");
        }

        // Policy rule 2: DTI Ceiling 50.0%
        if (dti.compareTo(new BigDecimal("50.0")) > 0) {
            return new BnplUnderwritingResult(false, BigDecimal.ZERO, new BigDecimal("82.0"), "HIGH_DTI", dti, "Debt-to-Income ratio " + dti + "% exceeds maximum 50.0% risk threshold");
        }

        // Calculate dynamic credit limit based on score and income
        BigDecimal limitMultiplier = (creditScore >= 720) ? new BigDecimal("0.75") :
                                     (creditScore >= 660) ? new BigDecimal("0.50") : new BigDecimal("0.30");
        BigDecimal maxApprovedLimit = income.multiply(limitMultiplier).setScale(2, RoundingMode.HALF_UP);

        if (request.purchaseAmount().compareTo(maxApprovedLimit) > 0) {
            return new BnplUnderwritingResult(false, maxApprovedLimit, new BigDecimal("65.0"), "CAPACITY_EXCEEDED", dti, "Purchase amount $" + request.purchaseAmount() + " exceeds approved limit $" + maxApprovedLimit);
        }

        BigDecimal riskScore = new BigDecimal("100")
            .subtract(new BigDecimal(creditScore - 580).multiply(new BigDecimal("0.35")))
            .add(dti.multiply(new BigDecimal("0.30")))
            .setScale(1, RoundingMode.HALF_UP);
        if (riskScore.compareTo(new BigDecimal("5.0")) < 0) riskScore = new BigDecimal("5.0");
        if (riskScore.compareTo(new BigDecimal("95.0")) > 0) riskScore = new BigDecimal("95.0");

        String riskTier = (creditScore >= 720 && dti.compareTo(new BigDecimal("35.0")) <= 0) ? "PRIME" :
                          (creditScore >= 650) ? "NEAR_PRIME" : "MODERATE_RISK";

        return new BnplUnderwritingResult(true, maxApprovedLimit, riskScore, riskTier, dti, "Automated credit decision approved under standard underwriting policy");
    }

    /**
     * Underwrites and activates a new BNPL loan, creates multi-tranche schedule,
     * immediately disburses merchant wallet balance minus MDR, and captures down payment.
     */
    public synchronized BnplLoanRecord underwriteAndCreateLoan(BnplUnderwritingRequest request) {
        BnplUnderwritingResult decision = underwriteCustomer(request);
        if (!decision.approved()) {
            throw new IllegalArgumentException("BNPL Underwriting Declined: " + decision.decisionReason());
        }

        String loanId = "BNPL-" + LocalDate.now().getYear() + "-US-" + (1000 + new Random().nextInt(9000));
        BigDecimal purchaseAmount = request.purchaseAmount().setScale(2, RoundingMode.HALF_UP);
        BnplLoanPlanType plan = request.planType();

        // Merchant take-rate: 2.99% + $0.30
        BigDecimal merchantFee = purchaseAmount.multiply(MERCHANT_TAKE_RATE_PCT).setScale(2, RoundingMode.HALF_UP).add(MERCHANT_FLAT_FEE);
        BigDecimal merchantDisbursed = purchaseAmount.subtract(merchantFee);

        LocalDate today = LocalDate.now();
        Instant now = Instant.now();

        BigDecimal downPayment;
        BigDecimal financedPrincipal;
        BigDecimal totalInterestCharged = BigDecimal.ZERO;
        List<BnplTrancheSchedule> tranches = new ArrayList<>();

        if (plan == BnplLoanPlanType.PAY_IN_4) {
            // Pay in 4: 25% down payment collected immediately, 3 installments bi-weekly (0% APR)
            downPayment = purchaseAmount.multiply(new BigDecimal("0.25")).setScale(2, RoundingMode.HALF_UP);
            financedPrincipal = purchaseAmount.subtract(downPayment);
            BigDecimal biweeklyAmount = financedPrincipal.divide(new BigDecimal(3), 2, RoundingMode.HALF_UP);
            BigDecimal tranche4Adjustment = financedPrincipal.subtract(biweeklyAmount.multiply(new BigDecimal(2)));

            // Tranche 1: Down payment (PAID)
            tranches.add(new BnplTrancheSchedule(1, downPayment, BigDecimal.ZERO, BigDecimal.ZERO, downPayment, downPayment, today, now, BnplTrancheStatus.PAID, 0));
            // Tranche 2: +14 days
            tranches.add(new BnplTrancheSchedule(2, biweeklyAmount, BigDecimal.ZERO, BigDecimal.ZERO, biweeklyAmount, BigDecimal.ZERO, today.plusDays(14), null, BnplTrancheStatus.SCHEDULED, 0));
            // Tranche 3: +28 days
            tranches.add(new BnplTrancheSchedule(3, biweeklyAmount, BigDecimal.ZERO, BigDecimal.ZERO, biweeklyAmount, BigDecimal.ZERO, today.plusDays(28), null, BnplTrancheStatus.SCHEDULED, 0));
            // Tranche 4: +42 days (with penny adjustment)
            tranches.add(new BnplTrancheSchedule(4, tranche4Adjustment, BigDecimal.ZERO, BigDecimal.ZERO, tranche4Adjustment, BigDecimal.ZERO, today.plusDays(42), null, BnplTrancheStatus.SCHEDULED, 0));

        } else {
            // Monthly Amortization (6, 12, or 24 months)
            // 10% Down Payment
            downPayment = purchaseAmount.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
            financedPrincipal = purchaseAmount.subtract(downPayment);

            int n = plan.getTotalTranches();
            double r = plan.getAnnualPercentageRate().doubleValue() / 100.0 / 12.0; // monthly rate
            double p = financedPrincipal.doubleValue();
            double monthlyPmtDouble = (p * r * Math.pow(1 + r, n)) / (Math.pow(1 + r, n) - 1);
            BigDecimal monthlyPayment = BigDecimal.valueOf(monthlyPmtDouble).setScale(2, RoundingMode.HALF_UP);

            totalInterestCharged = monthlyPayment.multiply(new BigDecimal(n)).subtract(financedPrincipal).setScale(2, RoundingMode.HALF_UP);

            // Tranche 1: Down payment (PAID)
            tranches.add(new BnplTrancheSchedule(1, downPayment, BigDecimal.ZERO, BigDecimal.ZERO, downPayment, downPayment, today, now, BnplTrancheStatus.PAID, 0));

            BigDecimal remainingP = financedPrincipal;
            for (int i = 1; i <= n; i++) {
                BigDecimal intDue = remainingP.multiply(BigDecimal.valueOf(r)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal princDue = (i == n) ? remainingP : monthlyPayment.subtract(intDue);
                remainingP = remainingP.subtract(princDue);

                tranches.add(new BnplTrancheSchedule(
                    i + 1, princDue, intDue, BigDecimal.ZERO, princDue.add(intDue), BigDecimal.ZERO,
                    today.plusDays(30L * i), null, BnplTrancheStatus.SCHEDULED, 0
                ));
            }
        }

        BigDecimal totalRepayable = downPayment.add(financedPrincipal).add(totalInterestCharged);
        BigDecimal remainingBalance = totalRepayable.subtract(downPayment);

        BnplLoanRecord record = new BnplLoanRecord(
            loanId, request.customerId(), request.customerName(), request.customerEmail(),
            request.merchantId(), request.merchantName(), purchaseAmount, downPayment,
            merchantDisbursed, merchantFee, financedPrincipal, plan.getAnnualPercentageRate(),
            totalInterestCharged, totalRepayable, downPayment, remainingBalance, plan,
            BnplLoanStatus.ACTIVE, request.selfReportedCreditScore(), decision.riskScore(),
            tranches, now, now.plusSeconds(86400L * plan.getCadenceDays() * plan.getTotalTranches())
        );

        registerLoan(record);
        log.info("BNPL Loan created and activated: [ID: {} | Merchant Disbursed: ${} | Financed: ${} | Plan: {}]",
            loanId, merchantDisbursed, financedPrincipal, plan.getDisplayName());

        return record;
    }

    /**
     * Executes repayment of a scheduled installment tranche.
     */
    public synchronized BnplLoanRecord payTranche(String loanId, int trancheNumber) {
        BnplLoanRecord existing = loanStore.get(loanId);
        if (existing == null) {
            throw new NoSuchElementException("BNPL Loan not found: " + loanId);
        }

        List<BnplTrancheSchedule> updatedTranches = new ArrayList<>();
        BigDecimal paymentMade = BigDecimal.ZERO;
        boolean found = false;

        for (BnplTrancheSchedule t : existing.tranches()) {
            if (t.trancheNumber() == trancheNumber) {
                if (t.status() == BnplTrancheStatus.PAID) {
                    throw new IllegalStateException("Tranche " + trancheNumber + " is already fully settled");
                }
                paymentMade = t.totalAmountDue();
                updatedTranches.add(new BnplTrancheSchedule(
                    t.trancheNumber(), t.principalDue(), t.interestDue(), t.lateFeeDue(),
                    t.totalAmountDue(), t.totalAmountDue(), t.dueDate(), Instant.now(),
                    BnplTrancheStatus.PAID, t.dunningAttemptCount()
                ));
                found = true;
            } else {
                updatedTranches.add(t);
            }
        }

        if (!found) {
            throw new NoSuchElementException("Tranche number " + trancheNumber + " does not exist for loan " + loanId);
        }

        BigDecimal newPaidSoFar = existing.totalPaidSoFar().add(paymentMade);
        BigDecimal newRemaining = existing.remainingBalance().subtract(paymentMade);
        if (newRemaining.compareTo(BigDecimal.ZERO) < 0) newRemaining = BigDecimal.ZERO;

        boolean allPaid = updatedTranches.stream().allMatch(t -> t.status() == BnplTrancheStatus.PAID);
        BnplLoanStatus newStatus = allPaid ? BnplLoanStatus.PAID_OFF :
            updatedTranches.stream().anyMatch(t -> t.status() == BnplTrancheStatus.OVERDUE || t.status() == BnplTrancheStatus.DUNNING_RETRY) ?
            BnplLoanStatus.DELINQUENT : BnplLoanStatus.ACTIVE;

        BnplLoanRecord updated = new BnplLoanRecord(
            existing.loanId(), existing.customerId(), existing.customerName(), existing.customerEmail(),
            existing.merchantId(), existing.merchantName(), existing.totalPurchaseAmount(), existing.downPaymentAmount(),
            existing.merchantDisbursedAmount(), existing.merchantFee(), existing.totalFinancedAmount(), existing.interestRateApr(),
            existing.totalInterestCharged(), existing.totalRepayable(), newPaidSoFar, newRemaining,
            existing.planType(), newStatus, existing.creditScore(), existing.riskScore(),
            updatedTranches, existing.createdAt(), existing.maturedAt()
        );

        registerLoan(updated);
        log.info("Tranche {} paid on loan {}. New remaining balance: ${}", trancheNumber, loanId, newRemaining);
        return updated;
    }

    /**
     * Executes the Smart Dunning Waterfall Cycle on overdue installments.
     * Transitions through soft retry, card rotation, late fee assessment, and write-off.
     */
    public synchronized BnplLoanRecord triggerDunningCycle(String loanId) {
        BnplLoanRecord existing = loanStore.get(loanId);
        if (existing == null) {
            throw new NoSuchElementException("BNPL Loan not found: " + loanId);
        }

        List<BnplTrancheSchedule> updatedTranches = new ArrayList<>();
        boolean modified = false;

        for (BnplTrancheSchedule t : existing.tranches()) {
            if (!modified && (t.status() == BnplTrancheStatus.SCHEDULED || t.status() == BnplTrancheStatus.OVERDUE || t.status() == BnplTrancheStatus.DUNNING_RETRY)) {
                int attempts = t.dunningAttemptCount() + 1;
                BnplTrancheStatus newTrancheStatus;
                BigDecimal lateFee = t.lateFeeDue();

                if (attempts == 1) {
                    newTrancheStatus = BnplTrancheStatus.DUNNING_RETRY; // Soft retry primary card
                } else if (attempts == 2) {
                    newTrancheStatus = BnplTrancheStatus.DUNNING_RETRY; // Backup card rotation
                } else if (attempts == 3) {
                    newTrancheStatus = BnplTrancheStatus.OVERDUE;
                    lateFee = STANDARD_LATE_FEE; // Apply statutory $7.00 late fee
                } else {
                    newTrancheStatus = BnplTrancheStatus.WRITTEN_OFF; // Default & provision to bad-debt reserve
                }

                BigDecimal newTotalDue = t.principalDue().add(t.interestDue()).add(lateFee);

                updatedTranches.add(new BnplTrancheSchedule(
                    t.trancheNumber(), t.principalDue(), t.interestDue(), lateFee,
                    newTotalDue, t.amountPaid(), t.dueDate(), t.paidAt(), newTrancheStatus, attempts
                ));
                modified = true;
            } else {
                updatedTranches.add(t);
            }
        }

        BnplLoanStatus newLoanStatus = updatedTranches.stream().anyMatch(t -> t.status() == BnplTrancheStatus.WRITTEN_OFF) ?
            BnplLoanStatus.DEFAULTED_WRITTEN_OFF : BnplLoanStatus.DELINQUENT;

        BigDecimal revisedRepayable = updatedTranches.stream().map(BnplTrancheSchedule::totalAmountDue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal revisedRemaining = revisedRepayable.subtract(existing.totalPaidSoFar());

        BnplLoanRecord updated = new BnplLoanRecord(
            existing.loanId(), existing.customerId(), existing.customerName(), existing.customerEmail(),
            existing.merchantId(), existing.merchantName(), existing.totalPurchaseAmount(), existing.downPaymentAmount(),
            existing.merchantDisbursedAmount(), existing.merchantFee(), existing.totalFinancedAmount(), existing.interestRateApr(),
            existing.totalInterestCharged(), revisedRepayable, existing.totalPaidSoFar(), revisedRemaining,
            existing.planType(), newLoanStatus, existing.creditScore(), existing.riskScore(),
            updatedTranches, existing.createdAt(), existing.maturedAt()
        );

        registerLoan(updated);
        log.info("Executed Smart Dunning Cycle for loan {}. Status: {}", loanId, newLoanStatus);
        return updated;
    }
}
