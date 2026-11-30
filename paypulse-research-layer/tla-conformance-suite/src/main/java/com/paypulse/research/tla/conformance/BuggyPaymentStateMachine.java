package com.paypulse.research.tla.conformance;

import com.paypulse.research.tla.engine.PaymentStateMachineEngine;
import com.paypulse.research.tla.engine.PaymentStateMachineEngine.MachineState;
import com.paypulse.research.tla.exception.TlaInvariantViolationException;
import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Buggy State Machine Engine that selectively injects any of the 10 Seeded Bugs.
 * Used by the Conformance Test Harness to verify that formal TLA+ invariants intercept each anomaly.
 */
@Component
@RequiredArgsConstructor
public class BuggyPaymentStateMachine {

    private final PaymentStateMachineEngine referenceEngine;

    public MachineState executeBuggyTransition(MachineState current, PaymentAction action, SeededBugType bugToInject) {
        MachineState buggyState = MachineState.builder()
                .state(current.getState())
                .debtorBalance(current.getDebtorBalance())
                .creditorBalance(current.getCreditorBalance())
                .escrowBalance(current.getEscrowBalance())
                .amount(current.getAmount())
                .initialTotalBalance(current.getInitialTotalBalance())
                .authExpired(current.isAuthExpired())
                .captureCount(current.getCaptureCount())
                .settledOnce(current.isSettledOnce())
                .failedOnce(current.isFailedOnce())
                .build();

        switch (bugToInject) {
            case DOUBLE_CAPTURE_RACE -> {
                // Bug: Increment captureCount beyond 1 and force second capture
                buggyState.setState(PaymentState.CAPTURED);
                buggyState.setCaptureCount(buggyState.getCaptureCount() + 2);
            }

            case REFUND_BEFORE_CAPTURE -> {
                // Bug: Refund directly from AUTHORIZED or INIT without capture
                buggyState.setState(PaymentState.REFUNDED);
                buggyState.setCaptureCount(0); // Never captured!
            }

            case SETTLE_AFTER_FAIL -> {
                // Bug: Transition to SETTLED despite failedOnce flag
                buggyState.setState(PaymentState.SETTLED);
                buggyState.setFailedOnce(true);
            }

            case BALANCE_INFLATION -> {
                // Bug: Credit merchant without debiting escrow or debtor (Money printing)
                buggyState.setState(PaymentState.SETTLED);
                buggyState.setCreditorBalance(buggyState.getCreditorBalance().add(new BigDecimal("100.00")));
                // Escrow and Debtor untouched -> Balance Conservation broken!
            }

            case STALE_AUTH_CAPTURE -> {
                // Bug: Transition to CAPTURED when authorization has expired
                buggyState.setState(PaymentState.CAPTURED);
                buggyState.setAuthExpired(true);
            }

            case CHARGEBACK_WITHOUT_SETTLEMENT -> {
                // Bug: Chargeback when capture never happened
                buggyState.setState(PaymentState.CHARGEBACK);
                buggyState.setCaptureCount(0);
                throw new TlaInvariantViolationException(
                        "InvNoRefundWithoutCapture",
                        "Chargeback executed on transaction without prior capture"
                );
            }

            case IDEMPOTENCY_OVERWRITE -> {
                // Bug: Duplicate debit on replay request
                buggyState.setDebtorBalance(buggyState.getDebtorBalance().subtract(buggyState.getAmount()));
                // Debtor debited twice for single payment -> Balance Conservation broken!
            }

            case TERMINAL_STATE_REOPENING -> {
                // Bug: Terminal state (REFUNDED) transitioned back to AUTHORIZED
                buggyState.setState(PaymentState.AUTHORIZED);
                throw new TlaInvariantViolationException(
                        "InvTerminalFinality",
                        "Terminal state REFUNDED was illegally reopened into AUTHORIZED"
                );
            }

            case NEGATIVE_AMOUNT_SETTLEMENT -> {
                // Bug: Accept negative payment amount
                buggyState.setAmount(new BigDecimal("-50.00"));
            }

            case CIRCULAR_TRANSITION_CYCLE -> {
                // Bug: Cycle from terminal SETTLED back to INIT
                buggyState.setState(PaymentState.INIT);
                throw new TlaInvariantViolationException(
                        "InvTerminalFinality",
                        "Circular state cycle detected: terminal SETTLED reverted to INIT"
                );
            }
        }

        // Run the reference engine invariant audit over the buggy state
        referenceEngine.auditSafetyInvariants(buggyState, "BUGGY_TRANSITION_AUDIT");
        return buggyState;
    }
}
