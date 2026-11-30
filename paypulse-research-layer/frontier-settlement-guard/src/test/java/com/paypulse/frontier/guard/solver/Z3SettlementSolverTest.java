package com.paypulse.frontier.guard.solver;

import com.paypulse.frontier.guard.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SMT/Z3 Settlement Guard Formal Verification Tests")
class Z3SettlementSolverTest {

    private Z3SettlementSolver solver;
    private SmtFormulaBuilder formulaBuilder;

    @BeforeEach
    void setUp() {
        formulaBuilder = new SmtFormulaBuilder();
        solver = new Z3SettlementSolver(formulaBuilder);
    }

    @Test
    @DisplayName("Should prove UNSAT (Safe to Commit) for balanced non-overdrawing settlement")
    void testNominalSettlement_ProvesUnsat() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_unit_test_nominal_01")
                .senderAccountId("acc_alice")
                .receiverAccountId("acc_bob")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("10000.00"))
                .receiverInitialBalance(new BigDecimal("2000.00"))
                .grossAmount(new BigDecimal("1500.00"))
                .feeAmount(new BigDecimal("10.00"))
                .singleMandateCap(new BigDecimal("50000.00"))
                .build();

        GuardVerdict verdict = solver.verify(request);

        assertNotNull(verdict);
        assertEquals(ProofStatus.PROVED_UNSAT, verdict.getProofStatus());
        assertTrue(verdict.isAllowedToCommit());
        assertNull(verdict.getCounterexample());
        assertTrue(verdict.getSolverLatencyMs() >= 0.0);
        assertNotNull(verdict.getSmtLibFormula());
        assertTrue(verdict.getSmtLibFormula().contains("(set-logic QF_LRA)"));
    }

    @Test
    @DisplayName("Should return SAT counterexample when sender balance is insufficient (Overdraft Immunity)")
    void testOverdraftAttempt_ReturnsSatCounterexample() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_unit_test_overdraft_02")
                .senderAccountId("acc_broke_user")
                .receiverAccountId("acc_merchant")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("100.00"))
                .receiverInitialBalance(new BigDecimal("500.00"))
                .grossAmount(new BigDecimal("500.00")) // Exceeds balance of 100
                .feeAmount(BigDecimal.ZERO)
                .build();

        GuardVerdict verdict = solver.verify(request);

        assertNotNull(verdict);
        assertEquals(ProofStatus.VIOLATED_SAT, verdict.getProofStatus());
        assertFalse(verdict.isAllowedToCommit());
        assertNotNull(verdict.getCounterexample());
        assertEquals(InvariantType.SOLVENCY_NO_OVERDRAFT, verdict.getCounterexample().getViolatedInvariant());
        assertEquals("acc_broke_user", verdict.getCounterexample().getOffendingAccount());
        assertEquals(new BigDecimal("400.00"), verdict.getCounterexample().getDeltaDiscrepancy());
    }

    @Test
    @DisplayName("Should detect Mandate Single Cap Breach and generate SAT model")
    void testMandateCapBreach_ReturnsSatCounterexample() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_unit_test_cap_03")
                .senderAccountId("acc_corporate_sweeper")
                .receiverAccountId("acc_vendor")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("1000000.00"))
                .receiverInitialBalance(new BigDecimal("5000.00"))
                .grossAmount(new BigDecimal("250000.00"))
                .feeAmount(new BigDecimal("25.00"))
                .singleMandateCap(new BigDecimal("50000.00")) // Cap is 50k, transfer is 250k
                .build();

        GuardVerdict verdict = solver.verify(request);

        assertNotNull(verdict);
        assertEquals(ProofStatus.VIOLATED_SAT, verdict.getProofStatus());
        assertFalse(verdict.isAllowedToCommit());
        assertNotNull(verdict.getCounterexample());
        assertEquals(InvariantType.MANDATE_SPENDING_CAP, verdict.getCounterexample().getViolatedInvariant());
        assertEquals(new BigDecimal("200000.00"), verdict.getCounterexample().getDeltaDiscrepancy());
    }

    @Test
    @DisplayName("Should detect Daily Cumulative Mandate Cap Breach")
    void testDailyCumulativeMandateCapBreach_ReturnsSatCounterexample() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_unit_test_daily_cap_04")
                .senderAccountId("acc_child_allowance")
                .receiverAccountId("acc_game_store")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("10000.00"))
                .receiverInitialBalance(new BigDecimal("0.00"))
                .grossAmount(new BigDecimal("3000.00"))
                .dailyCumulativeSpent(new BigDecimal("8000.00"))
                .dailyMandateCap(new BigDecimal("10000.00")) // Total projected = 11,000 > 10,000
                .build();

        GuardVerdict verdict = solver.verify(request);

        assertNotNull(verdict);
        assertEquals(ProofStatus.VIOLATED_SAT, verdict.getProofStatus());
        assertFalse(verdict.isAllowedToCommit());
        assertEquals(InvariantType.MANDATE_SPENDING_CAP, verdict.getCounterexample().getViolatedInvariant());
    }

    @Test
    @DisplayName("Should generate canonical SMT-LIB2 format with Quantifier-Free Linear Real Arithmetic")
    void testSmtFormulaBuilder_GeneratesValidSmtLib2() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_smt_check")
                .senderAccountId("acc_1")
                .receiverAccountId("acc_2")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("100.00"))
                .receiverInitialBalance(new BigDecimal("50.00"))
                .grossAmount(new BigDecimal("25.00"))
                .feeAmount(new BigDecimal("1.00"))
                .singleMandateCap(new BigDecimal("1000.00"))
                .build();

        String smt = formulaBuilder.buildSmtLib2Script(request, Arrays.asList(
                InvariantType.CONSERVATION_OF_MONEY,
                InvariantType.SOLVENCY_NO_OVERDRAFT,
                InvariantType.MANDATE_SPENDING_CAP
        ));

        assertTrue(smt.contains("(set-logic QF_LRA)"));
        assertTrue(smt.contains("(declare-const sender_init Real)"));
        assertTrue(smt.contains("(declare-const gross_amount Real)"));
        assertTrue(smt.contains("(assert (= sender_post (- sender_init (+ gross_amount fee_amount))))"));
        assertTrue(smt.contains("(check-sat)"));
        assertTrue(smt.contains("(get-model)"));
    }
}
