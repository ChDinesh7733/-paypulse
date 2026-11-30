package com.paypulse.payment.bnpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BnplServiceTest {

    private BnplService bnplService;

    @BeforeEach
    void setUp() {
        bnplService = new BnplService();
    }

    @Test
    @DisplayName("Test 1: Automated Underwriting Approval for Prime Customer")
    void testUnderwritingApproval() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-100", "Alice Morgan", "alice@example.com",
            "MERCH-01", "Tesla Store", new BigDecimal("1200.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("8500.00"),
            new BigDecimal("1200.00"), 740
        );

        BnplUnderwritingResult result = bnplService.underwriteCustomer(request);

        assertTrue(result.approved(), "Prime customer should be approved");
        assertEquals("PRIME", result.riskTier());
        assertTrue(result.approvedCreditLimit().compareTo(new BigDecimal("1200.00")) >= 0);
        assertTrue(result.estimatedDtiRatio().compareTo(new BigDecimal("20.00")) <= 0);
    }

    @Test
    @DisplayName("Test 2: Automated Underwriting Rejection for Subprime Credit Score (< 580)")
    void testUnderwritingRejectionLowCreditScore() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-200", "Bob Subprime", "bob@example.com",
            "MERCH-01", "Tesla Store", new BigDecimal("800.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("4000.00"),
            new BigDecimal("800.00"), 520
        );

        BnplUnderwritingResult result = bnplService.underwriteCustomer(request);

        assertFalse(result.approved(), "Customer with credit score < 580 must be declined");
        assertEquals("SUBPRIME", result.riskTier());
        assertTrue(result.decisionReason().contains("underwriting floor"));
    }

    @Test
    @DisplayName("Test 3: Automated Underwriting Rejection for Excessive Debt-to-Income (> 50%)")
    void testUnderwritingRejectionHighDti() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-300", "Charlie Leveraged", "charlie@example.com",
            "MERCH-01", "Apple Store", new BigDecimal("600.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("3000.00"),
            new BigDecimal("1800.00"), 680 // DTI = 60.0%
        );

        BnplUnderwritingResult result = bnplService.underwriteCustomer(request);

        assertFalse(result.approved(), "Customer with DTI > 50% must be declined");
        assertEquals("HIGH_DTI", result.riskTier());
        assertTrue(result.decisionReason().contains("risk threshold"));
    }

    @Test
    @DisplayName("Test 4: Pay in 4 Schedule Creation, 0% APR and Merchant Payout Invariant")
    void testPayInFourScheduleCreationAndZeroApr() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-400", "Diana Prince", "diana@amazon.com",
            "MERCH-BESTBUY-01", "Best Buy Corp", new BigDecimal("1000.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("9000.00"),
            new BigDecimal("1000.00"), 760
        );

        BnplLoanRecord loan = bnplService.underwriteAndCreateLoan(request);

        assertNotNull(loan);
        assertEquals(new BigDecimal("1000.00"), loan.totalPurchaseAmount());
        assertEquals(new BigDecimal("250.00"), loan.downPaymentAmount(), "25% down payment");
        assertEquals(new BigDecimal("750.00"), loan.totalFinancedAmount());
        assertTrue(loan.totalInterestCharged().compareTo(BigDecimal.ZERO) == 0, "Pay in 4 must be 0% APR");
        assertEquals(new BigDecimal("1000.00"), loan.totalRepayable());

        // Merchant take rate: 2.99% of $1000 ($29.90) + $0.30 = $30.20 fee -> Disbursed $969.80
        assertEquals(new BigDecimal("30.20"), loan.merchantFee());
        assertEquals(new BigDecimal("969.80"), loan.merchantDisbursedAmount());

        // Tranches
        assertEquals(4, loan.tranches().size());
        assertEquals(BnplTrancheStatus.PAID, loan.tranches().get(0).status(), "Down payment is captured immediately");
        assertEquals(BnplTrancheStatus.SCHEDULED, loan.tranches().get(1).status());
        assertEquals(BnplTrancheStatus.SCHEDULED, loan.tranches().get(2).status());
        assertEquals(BnplTrancheStatus.SCHEDULED, loan.tranches().get(3).status());

        // Sum of installments equals purchase amount
        BigDecimal sumDue = loan.tranches().stream()
            .map(BnplTrancheSchedule::totalAmountDue)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("1000.00"), sumDue);
    }

    @Test
    @DisplayName("Test 5: Monthly Amortized Loan Schedule (6 Months @ 14.99% APR)")
    void testMonthlyAmortizedLoanSchedule() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-500", "Ethan Hunt", "ethan@imf.org",
            "MERCH-MACYS", "Macy's Department Store", new BigDecimal("2000.00"),
            BnplLoanPlanType.MONTHLY_6_MONTHS, new BigDecimal("12000.00"),
            new BigDecimal("1500.00"), 780
        );

        BnplLoanRecord loan = bnplService.underwriteAndCreateLoan(request);

        assertNotNull(loan);
        assertEquals(new BigDecimal("200.00"), loan.downPaymentAmount(), "10% down payment");
        assertEquals(new BigDecimal("1800.00"), loan.totalFinancedAmount());
        assertTrue(loan.totalInterestCharged().compareTo(BigDecimal.ZERO) > 0, "Interest must be positive");
        assertEquals(7, loan.tranches().size(), "Down payment + 6 monthly tranches = 7 tranches");
    }

    @Test
    @DisplayName("Test 6: Tranche Repayment Lifecycle Transition to PAID_OFF")
    void testTrancheRepaymentLifecycle() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-600", "Fiona Gallagher", "fiona@gallagher.net",
            "MERCH-TARGET", "Target Store", new BigDecimal("400.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("5000.00"),
            new BigDecimal("500.00"), 710
        );

        BnplLoanRecord loan = bnplService.underwriteAndCreateLoan(request);
        assertEquals(BnplLoanStatus.ACTIVE, loan.status());

        // Pay tranche 2 ($100)
        loan = bnplService.payTranche(loan.loanId(), 2);
        assertEquals(new BigDecimal("200.00"), loan.totalPaidSoFar());

        // Pay tranche 3 ($100)
        loan = bnplService.payTranche(loan.loanId(), 3);
        assertEquals(new BigDecimal("300.00"), loan.totalPaidSoFar());

        // Pay tranche 4 ($100)
        loan = bnplService.payTranche(loan.loanId(), 4);
        assertEquals(new BigDecimal("400.00"), loan.totalPaidSoFar());
        assertTrue(loan.remainingBalance().compareTo(BigDecimal.ZERO) == 0, "Remaining balance must be zero");
        assertEquals(BnplLoanStatus.PAID_OFF, loan.status(), "Loan must transition to PAID_OFF when all tranches settled");
    }

    @Test
    @DisplayName("Test 7: Smart Dunning Waterfall Cycle, Late Fee Assessment and Bad-Debt Provisioning")
    void testSmartDunningWaterfallAndLateFee() {
        BnplUnderwritingRequest request = new BnplUnderwritingRequest(
            "CUST-700", "George Delinquent", "george@overdue.org",
            "MERCH-NEWEGG", "Newegg Tech", new BigDecimal("800.00"),
            BnplLoanPlanType.PAY_IN_4, new BigDecimal("4500.00"),
            new BigDecimal("600.00"), 640
        );

        BnplLoanRecord loan = bnplService.underwriteAndCreateLoan(request);

        // Cycle 1: Soft retry primary card
        loan = bnplService.triggerDunningCycle(loan.loanId());
        assertEquals(BnplTrancheStatus.DUNNING_RETRY, loan.tranches().get(1).status());
        assertEquals(1, loan.tranches().get(1).dunningAttemptCount());

        // Cycle 2: Backup card rotation
        loan = bnplService.triggerDunningCycle(loan.loanId());
        assertEquals(BnplTrancheStatus.DUNNING_RETRY, loan.tranches().get(1).status());
        assertEquals(2, loan.tranches().get(1).dunningAttemptCount());

        // Cycle 3: Late fee assessment ($7.00)
        loan = bnplService.triggerDunningCycle(loan.loanId());
        assertEquals(BnplTrancheStatus.OVERDUE, loan.tranches().get(1).status());
        assertEquals(new BigDecimal("7.00"), loan.tranches().get(1).lateFeeDue());
        assertEquals(BnplLoanStatus.DELINQUENT, loan.status());

        // Cycle 4: Bad-debt default & write-off
        loan = bnplService.triggerDunningCycle(loan.loanId());
        assertEquals(BnplTrancheStatus.WRITTEN_OFF, loan.tranches().get(1).status());
        assertEquals(BnplLoanStatus.DEFAULTED_WRITTEN_OFF, loan.status());
    }
}
