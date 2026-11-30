package com.paypulse.frontier.tla.engine;

import com.paypulse.frontier.tla.model.FormalHold;
import com.paypulse.frontier.tla.model.HoldState;
import com.paypulse.frontier.tla.model.HoldTransitionAction;
import com.paypulse.frontier.tla.model.HoldTransitionVerdict;
import com.paypulse.frontier.tla.model.StateSpaceExplorationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class MachineCheckedHoldStateMachineTest {

    private MachineCheckedHoldStateMachine stateMachine;
    private TlaStateSpaceExplorer explorer;

    @BeforeEach
    void setUp() {
        stateMachine = new MachineCheckedHoldStateMachine();
        explorer = new TlaStateSpaceExplorer();
    }

    private FormalHold createHold(BigDecimal balance, BigDecimal holdAmount) {
        return FormalHold.builder()
                .holdId("test_hold_1")
                .accountId("acc_alice")
                .merchantId("merch_bob")
                .currency("USD")
                .authorizedAmount(holdAmount)
                .capturedAmount(BigDecimal.ZERO)
                .remainingEscrowAmount(holdAmount)
                .initialCustomerBalance(balance)
                .availableCustomerBalance(balance.subtract(holdAmount))
                .state(HoldState.AUTHORIZED)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("TLA+ Invariant: Partial capture maintains balance conservation and updates state")
    void testAuthorizedHold_PartialCapture_Success() {
        FormalHold hold = createHold(new BigDecimal("500.00"), new BigDecimal("100.00"));

        HoldTransitionVerdict verdict = stateMachine.transition(
                hold,
                HoldTransitionAction.CAPTURE_PARTIAL,
                new BigDecimal("35.00")
        );

        assertTrue(verdict.isTransitionAllowed());
        assertTrue(verdict.isBalancePreservationProved());
        assertTrue(verdict.isNoOverCaptureProved());
        assertEquals(HoldState.AUTHORIZED, verdict.getPreviousState());
        assertEquals(HoldState.PARTIALLY_CAPTURED, verdict.getNewState());

        assertEquals(new BigDecimal("35.00"), hold.getCapturedAmount());
        assertEquals(new BigDecimal("65.00"), hold.getRemainingEscrowAmount());
        assertEquals(new BigDecimal("400.00"), hold.getAvailableCustomerBalance());

        // Balance conservation check: 400 + 65 + 35 == 500
        BigDecimal total = hold.getAvailableCustomerBalance()
                .add(hold.getRemainingEscrowAmount())
                .add(hold.getCapturedAmount());
        assertEquals(0, total.compareTo(new BigDecimal("500.00")));
    }

    @Test
    @DisplayName("TLA+ Invariant: Final capture with remainder returns unused escrow to available balance")
    void testPartiallyCaptured_FinalCapture_ReleasesUncapturedEscrow() {
        FormalHold hold = createHold(new BigDecimal("500.00"), new BigDecimal("100.00"));

        // Step 1: Partial capture $30 -> $70 escrow remains
        stateMachine.transition(hold, HoldTransitionAction.CAPTURE_PARTIAL, new BigDecimal("30.00"));
        assertEquals(HoldState.PARTIALLY_CAPTURED, hold.getState());
        assertEquals(new BigDecimal("70.00"), hold.getRemainingEscrowAmount());

        // Step 2: Final capture $50 out of remaining $70 -> $20 should return to available balance
        HoldTransitionVerdict finalVerdict = stateMachine.transition(
                hold,
                HoldTransitionAction.CAPTURE_FINAL,
                new BigDecimal("50.00")
        );

        assertTrue(finalVerdict.isTransitionAllowed());
        assertTrue(finalVerdict.isBalancePreservationProved());
        assertEquals(HoldState.FULLY_CAPTURED, hold.getState());
        assertEquals(new BigDecimal("80.00"), hold.getCapturedAmount());
        assertEquals(BigDecimal.ZERO, hold.getRemainingEscrowAmount());

        // Available balance: 400 + 20 remainder = 420
        assertEquals(new BigDecimal("420.00"), hold.getAvailableCustomerBalance());

        // Balance conservation: 420 (avail) + 0 (escrow) + 80 (captured) == 500
        BigDecimal total = hold.getAvailableCustomerBalance()
                .add(hold.getRemainingEscrowAmount())
                .add(hold.getCapturedAmount());
        assertEquals(0, total.compareTo(new BigDecimal("500.00")));
    }

    @Test
    @DisplayName("TLA+ Guard: Over-capture attempt is rejected and hold state unchanged")
    void testOverCapture_RejectedByGuard() {
        FormalHold hold = createHold(new BigDecimal("200.00"), new BigDecimal("50.00"));

        // Attempt to capture $75 on a $50 hold
        HoldTransitionVerdict verdict = stateMachine.transition(
                hold,
                HoldTransitionAction.CAPTURE_FINAL,
                new BigDecimal("75.00")
        );

        assertFalse(verdict.isTransitionAllowed());
        assertNotNull(verdict.getRejectionReason());
        assertTrue(verdict.getRejectionReason().contains("NoOverCapture"));
        assertEquals(HoldState.AUTHORIZED, hold.getState());
        assertEquals(BigDecimal.ZERO, hold.getCapturedAmount());
        assertEquals(new BigDecimal("50.00"), hold.getRemainingEscrowAmount());
    }

    @Test
    @DisplayName("TLA+ Invariant: Terminal states reject any subsequent state transitions")
    void testTerminalState_RejectsFurtherTransitions() {
        FormalHold hold = createHold(new BigDecimal("300.00"), new BigDecimal("100.00"));

        // Transition to RELEASED (terminal state)
        HoldTransitionVerdict releaseVerdict = stateMachine.transition(
                hold,
                HoldTransitionAction.RELEASE,
                new BigDecimal("100.00")
        );
        assertTrue(releaseVerdict.isTransitionAllowed());
        assertEquals(HoldState.RELEASED, hold.getState());
        assertTrue(hold.getState().isTerminal());

        // Attempting to capture a released hold must fail
        HoldTransitionVerdict captureAttempt = stateMachine.transition(
                hold,
                HoldTransitionAction.CAPTURE_FINAL,
                new BigDecimal("50.00")
        );
        assertFalse(captureAttempt.isTransitionAllowed());
        assertTrue(captureAttempt.getRejectionReason().contains("Terminal state violation"));
    }

    @Test
    @DisplayName("TLA+ Action: ExpireHold releases full escrow back to customer available balance")
    void testExpireHold_ReturnsFullEscrowToAvailableBalance() {
        FormalHold hold = createHold(new BigDecimal("1000.00"), new BigDecimal("250.00"));

        HoldTransitionVerdict expireVerdict = stateMachine.transition(
                hold,
                HoldTransitionAction.EXPIRE,
                new BigDecimal("250.00")
        );

        assertTrue(expireVerdict.isTransitionAllowed());
        assertEquals(HoldState.EXPIRED, hold.getState());
        assertEquals(BigDecimal.ZERO, hold.getRemainingEscrowAmount());
        assertEquals(new BigDecimal("1000.00"), hold.getAvailableCustomerBalance());

        BigDecimal total = hold.getAvailableCustomerBalance()
                .add(hold.getRemainingEscrowAmount())
                .add(hold.getCapturedAmount());
        assertEquals(0, total.compareTo(new BigDecimal("1000.00")));
    }

    @Test
    @DisplayName("TLC Model Checker: Exhaustive state space exploration proves 0 invariant violations")
    void testStateSpaceExplorer_ExhaustiveModelCheck_ZeroViolations() {
        // Run model checker for initial balance 100, max hold 100 (discretized into 20% increments)
        StateSpaceExplorationResult result = explorer.exploreStateSpace(100, 100);

        assertNotNull(result);
        assertTrue(result.isProvedSafe());
        assertEquals(0, result.getInvariantViolationsCount());
        assertTrue(result.getTotalStatesExplored() > 10, "Should explore multiple reachable states");
        assertTrue(result.getTransitionsEvaluated() > 10);
        assertTrue(result.getExplorationDurationMs() >= 0.0);
        assertEquals(4, result.getInvariantsVerified().size());
    }
}
